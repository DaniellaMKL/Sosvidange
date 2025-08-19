package com.ap2.sosvidange

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.ap2.sosvidange.databinding.ActivityModifyDeleteBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class ModifyDeleteActivity : AppCompatActivity() {

    // Liaison avec le layout via ViewBinding comme ca pas besoin de mettre R.id partout
    private lateinit var binding: ActivityModifyDeleteBinding
    // Firebase Auth pour gérer l'utilisateur connecté
    private lateinit var auth: FirebaseAuth
    // Firestore pour stocker et récupérer données utilisateurs
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // On lie le layout avec ViewBinding
        binding = ActivityModifyDeleteBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialisation Firebase Auth et Firestore
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // on prend l'utilisateur actuellement connecté et pouis pour arriver ici faut forcement etre connecter han
        val currentUser = auth.currentUser
        // S'il n'y a pas d'utilisateur connecté, renvoyer à l'écran principal juste pour la syntaxe sinon y'en a forcement un
        if (currentUser == null) {
            redirectToMain()
            return
        }

        // Charger les infos utilisateur depuis Firestore et les afficher dans les champs
        db.collection("utilisateurs")
            .document(currentUser.uid)
            .get()
            .addOnSuccessListener { document ->
                if (document.exists()) {
                    binding.etNom.setText(document.getString("nom_ut"))
                    binding.etPrenom.setText(document.getString("prenom_ut"))
                    binding.etEmail.setText(document.getString("email"))
                }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Erreur de chargement du profil", Toast.LENGTH_SHORT).show()
            }

        // Bouton pour retourner à l'accueil (HomeActivity)
        binding.cardHome.setOnClickListener {
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }

        // Bouton Modifier : lance la modification des infos utilisateur
        binding.btnModify.setOnClickListener {
            modifyUserInfo()
        }

        // Bouton Supprimer : lance la suppression du compte utilisateur
        binding.btnDelete.setOnClickListener {
            deleteUserAccount()
        }
    }

    // Fonction pour modifier les infos utilisateur
    private fun modifyUserInfo() {
        // Récupérer les valeurs des champs (nom, prénom, email, mot de passe)
        val nom = binding.etNom.text.toString().trim()
        val prenom = binding.etPrenom.text.toString().trim()
        val email = binding.etEmail.text.toString().trim()
        val newPassword = binding.etPassword.text.toString().trim()

        // Validation simple : tous les champs obligatoires doivent être remplis
        if (nom.isEmpty() || prenom.isEmpty() || email.isEmpty()) {
            Toast.makeText(this, "Tous les champs doivent être remplis", Toast.LENGTH_SHORT).show()
            return
        }
        // Vérifier que l'email est valide
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Email invalide", Toast.LENGTH_SHORT).show()
            return
        }
        // Si un nouveau mot de passe est saisi, vérifier qu'il fait au moins 6 caractères
        if (newPassword.isNotEmpty() && newPassword.length < 6) {
            Toast.makeText(this, "Mot de passe trop court (6 min)", Toast.LENGTH_SHORT).show()
            return
        }

        val user = auth.currentUser
        if (user != null) {
            // 1️⃣ Mise à jour des infos dans Firestore
            val updates = mapOf(
                "nom_ut" to nom,
                "prenom_ut" to prenom,
                "email" to email
            )
            db.collection("utilisateurs")
                .document(user.uid)
                .update(updates)
                .addOnSuccessListener {
                    Toast.makeText(this, "Profil Firestore mis à jour", Toast.LENGTH_SHORT).show()

                    // 2️⃣ Mise à jour de l'email dans Firebase Auth si modifié
                    if (email != user.email) {
                        user.updateEmail(email)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Email mis à jour dans Auth", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(this, "Erreur maj email Auth : ${e.message}", Toast.LENGTH_LONG).show()
                            }
                    }

                    // 3️⃣ Mise à jour du mot de passe si un nouveau est saisi
                    if (newPassword.isNotEmpty()) {
                        user.updatePassword(newPassword)
                            .addOnSuccessListener {
                                Toast.makeText(this, "Mot de passe mis à jour", Toast.LENGTH_SHORT).show()
                            }
                            .addOnFailureListener { e ->
                                Toast.makeText(this, "Erreur maj mot de passe : ${e.message}", Toast.LENGTH_LONG).show()
                            }
                    }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Erreur maj Firestore : ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    // Fonction pour supprimer le compte utilisateur
    private fun deleteUserAccount() {
        val user = auth.currentUser
        if (user != null) {
            // Supprimer les données Firestore de l'utilisateur
            db.collection("utilisateurs")
                .document(user.uid)
                .delete()
                .addOnSuccessListener {
                    // Puis supprimer l'utilisateur de Firebase Auth
                    user.delete()
                        .addOnSuccessListener {
                            Toast.makeText(this, "Compte supprimé", Toast.LENGTH_SHORT).show()
                            auth.signOut()
                            redirectToMain() // revenir à la page principale
                        }
                        .addOnFailureListener { e ->
                            Toast.makeText(this, "Erreur suppression Auth : ${e.message}", Toast.LENGTH_LONG).show()
                        }
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Erreur suppression Firestore : ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    // Fonction pour renvoyer à MainActivity
    private fun redirectToMain() {
        val intent = Intent(this, MainActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }
}
