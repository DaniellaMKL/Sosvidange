package com.ap2.sosvidange

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.util.Patterns
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.ap2.sosvidange.databinding.ActivityAuthBinding  //activation de binding pour remplacer findViewById()
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class AuthActivity : AppCompatActivity() {

    // ici les variables pour binder le layout et accéder à Firebase Auth et Firestore
    private lateinit var binding: ActivityAuthBinding //ca cest pour ne pas utiliser a chaque fois findViewById() cest un fichier creer automatiquement quand on active binding
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Je charge mon layout via le binding pour eviter d'ecrire findViewById() tout e temps
        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // J'initialise Firebase Auth et Firestore pour pouvoir créer des comptes et stocker des infos
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        // Là je désactive reCAPTCHA parce que ça peut bloquer les tests, je force la désactivation de plusieurs façons
        try {
            // Première méthode pour désactiver reCAPTCHA en mode test
            auth.firebaseAuthSettings.setAppVerificationDisabledForTesting(true)
            Log.d("Auth", "Méthode 1: reCAPTCHA désactivé")

            // Deuxième méthode: déconnecter et forcer la langue de l'app (reset)
            auth.signOut()
            auth.useAppLanguage()

            // Troisième méthode: encore désactiver reCAPTCHA
            val settings = auth.firebaseAuthSettings
            settings.setAppVerificationDisabledForTesting(true)

            Log.d("Auth", "Toutes les méthodes de désactivation appliquées")
        } catch (e: Exception) {
            // Si ça plante, je note l'erreur dans les logs
            Log.e("Auth", "Erreur désactivation reCAPTCHA: ${e.message}")
        }

        // J'attends 1 seconde avant d'activer les boutons (pour éviter les clics rapides qui plantent)
        binding.btnCreateAccount.postDelayed({
            // Quand c'est bon, j'active le clic sur le bouton créer compte et le bouton retour
            binding.btnCreateAccount.setOnClickListener { createAccount() }
            binding.btnBack.setOnClickListener { finish() }
            Log.d("Auth", "Boutons activés")
        }, 1000)
    }

    // Fonction qui gère la création de compte quand on clique sur "Créer un compte"
    private fun createAccount() {
        // Je récupère les valeurs dans les champs, en enlevant les espaces inutiles
        val email = binding.etEmail.text.toString().trim()
        val nom = binding.etNom.text.toString().trim()
        val prenom = binding.etPrenom.text.toString().trim()
        val adresse = binding.etAdresse.text.toString().trim()
        val password = binding.etPassword.text.toString().trim()

        // Validation rapide, je vérifie que l'email est pas vide et bien formaté
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            Toast.makeText(this, "Email invalide", Toast.LENGTH_SHORT).show()
            return
        }

        // Je vérifie que nom, prénom et adresse ne sont pas vides
        if (nom.isEmpty() || prenom.isEmpty() || adresse.isEmpty()) {
            Toast.makeText(this, "Tous les champs sont requis", Toast.LENGTH_SHORT).show()
            return
        }

        // Je vérifie que le mot de passe fait au moins 6 caractères (min requis par Firebase)
        if (password.length < 6) {
            Toast.makeText(this, "Mot de passe trop court (min 6 caractères)", Toast.LENGTH_SHORT).show()
            return
        }

        // Je désactive le bouton pour éviter plusieurs clics et j'affiche "Création..."
        binding.btnCreateAccount.isEnabled = false
        binding.btnCreateAccount.text = "Création..."

        Log.d("Auth", "Création compte pour: $email")

        // Avant de créer le compte, je vérifie si l'email existe déjà pour éviter les erreurs Firebase
        auth.fetchSignInMethodsForEmail(email)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val signInMethods = task.result?.signInMethods ?: emptyList()
                    if (signInMethods.isEmpty()) {
                        // Si l'email n'existe pas, je continue la création
                        proceedWithAccountCreation(email, password, nom, prenom, adresse)
                    } else {
                        // Sinon, je réactive le bouton et j'affiche un message
                        binding.btnCreateAccount.isEnabled = true
                        binding.btnCreateAccount.text = "Créer un compte"
                        Toast.makeText(this, "Cette adresse email est déjà utilisée", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    // Si je peux pas vérifier, j'essaie quand même de créer (au cas où)
                    Log.w("Auth", "Impossible de vérifier l'email, création directe")
                    proceedWithAccountCreation(email, password, nom, prenom, adresse)
                }
            }
    }

    // Ici je crée le compte avec Firebase Auth
    private fun proceedWithAccountCreation(email: String, password: String, nom: String, prenom: String, adresse: String) {
        auth.createUserWithEmailAndPassword(email, password)
            .addOnSuccessListener { result ->
                Log.d("Auth", "Compte créé avec succès")
                val user = result.user
                if (user != null) {
                    // Si tout est ok, je sauvegarde les infos perso dans Firestore
                    val utilisateur = Utilisateur(
                        id_ut = user.uid,
                        nom_ut = nom,
                        prenom_ut = prenom,
                        adresse_ut = adresse,
                        email = email
                    )

                    db.collection("utilisateurs").document(user.uid)
                        .set(utilisateur)
                        .addOnSuccessListener {
                            Log.d("Auth", "Utilisateur sauvegardé dans Firestore")
                            Toast.makeText(this, "Compte créé avec succès!", Toast.LENGTH_SHORT).show()
                            // Je lance l'activité Home et ferme celle-ci
                            startActivity(Intent(this, HomeActivity::class.java))
                            finish()
                        }
                        //le compte existe dans firebase mais pour fireauth ya un epetite erreur cest pas grave l'utilisateur peut continuer
                        .addOnFailureListener { e ->
                            Log.e("Auth", "Erreur Firestore", e)
                            Toast.makeText(this, "Compte créé mais erreur sauvegarde", Toast.LENGTH_SHORT).show()
                            // Même s'il y a un problème, je continue vers Home
                            startActivity(Intent(this, HomeActivity::class.java))
                            finish()
                        }
                }
            }
            .addOnFailureListener { e ->
                // Si la création échoue, je réactive le bouton et affiche un message d'erreur adapté
                Log.e("Auth", "Erreur création compte", e)
                binding.btnCreateAccount.isEnabled = true
                binding.btnCreateAccount.text = "Créer un compte"

                val message = when {
                    e.message?.contains("email address is already in use") == true ->
                        "Cette adresse email est déjà utilisée"
                    e.message?.contains("weak password") == true ->
                        "Mot de passe trop faible"
                    e.message?.contains("network") == true ->
                        "Problème de connexion, réessayez"
                    else -> "Erreur: ${e.message}"
                }
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
    }
}
