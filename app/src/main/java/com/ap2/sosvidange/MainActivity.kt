package com.ap2.sosvidange

import android.content.Intent
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.util.Patterns
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.ap2.sosvidange.databinding.ActivityMainBinding
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    // Liaison avec le layout via ViewBinding
    private lateinit var binding: ActivityMainBinding
    // Auth Firebase pour gérer la connexion utilisateur
    private lateinit var auth: FirebaseAuth
    // Client Google SignIn pour authentification Google
    private lateinit var googleSignInClient: GoogleSignInClient
    // Firestore pour stocker ou récupérer données utilisateurs
    private lateinit var db: FirebaseFirestore

    // Compteur pour détecter un tap secret (zone cachée)
    private var secretTapCount = 0
    // Nombre minimum de taps pour déclencher la zone admin
    private val maxSecretTaps = 5
    // Code secret à saisir après mot de passe pour accès admin
    private val secretCode = "MD1502"

    companion object {
        // Code de requête pour résultat Google SignIn
        private const val RC_SIGN_IN = 9001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // On lie le layout avec ViewBinding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialisation Firebase Auth
        auth = FirebaseAuth.getInstance()
        // Initialisation Firestore
        db = FirebaseFirestore.getInstance()

        // Configuration Google SignIn : on demande token ID et email
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id)) // clé du projet
            .requestEmail()
            .build()
        // Création du client Google SignIn avec options
        googleSignInClient = GoogleSignIn.getClient(this, gso)

        // Configure les boutons et listeners
        setupClickListeners()
        // Configure la zone cachée pour accès admin secret
        setupSecretZone()
    }

    //inavatiooonnnnn zone cachée qui détecte 5 taps pour afficher l'accès admin
    private fun setupSecretZone() {
        binding.secretTapZone.setOnClickListener {
            secretTapCount++  // à chaque tap, on incrémente
            if (secretTapCount >= maxSecretTaps) {
                showAdminPasswordDialog()  // si atteint 5 taps, ouvrir dialogue admin
                secretTapCount = 0  // réinitialiser compteur
            }
        }
    }

    // Affiche un dialogue où on peut saisir email + mot de passe + code admin
    private fun showAdminPasswordDialog() {
        val builder = AlertDialog.Builder(this)
        builder.setTitle("Accès Administrateur")

        // Crée un layout vertical pour saisir email + mdp+code
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 20, 50, 10)  // un peu de marge intérieure
        }

        // Champ email avec hint et type email
        val inputEmail = EditText(this).apply {
            hint = "Email"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }

        // Champ mot de passe + code admin, caché
        val inputPassword = EditText(this).apply {
            hint = "Mot de passe + code admin"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }

        // Ajout des champs au layout vertical
        layout.addView(inputEmail)
        layout.addView(inputPassword)
        builder.setView(layout)

        // Bouton Valider du dialogue
        builder.setPositiveButton("Valider") { dialog, _ ->
            val email = inputEmail.text.toString().trim()
            val enteredPasswordWithCode = inputPassword.text.toString()

            // Vérifier email non vide et valide
            if (TextUtils.isEmpty(email) || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                Toast.makeText(this, "Email invalide", Toast.LENGTH_SHORT).show()
                return@setPositiveButton
            }
            // Vérifier que le mdp+code n'est pas trop court (minimum 6 + longueur code)
            if (enteredPasswordWithCode.length < 6 + secretCode.length) {
                Toast.makeText(this, "Mot de passe + code admin trop court", Toast.LENGTH_SHORT).show()
                return@setPositiveButton
            }

            // Vérifier que la fin du texte correspond bien au code secret
            if (!enteredPasswordWithCode.endsWith(secretCode)) {
                Toast.makeText(this, "Code admin incorrect", Toast.LENGTH_SHORT).show()
                return@setPositiveButton
            }
            // Extraire le mot de passe réel en retirant le code secret
            val realPassword = enteredPasswordWithCode.removeSuffix(secretCode)

            // Essayer de connecter l'utilisateur avec email et mot de passe réel
            auth.signInWithEmailAndPassword(email, realPassword)
                .addOnSuccessListener {
                    val userId = auth.currentUser?.uid
                    if (userId != null) {
                        // Vérifier dans Firestore que cet utilisateur existe
                        db.collection("utilisateurs").document(userId)
                            .get()
                            .addOnSuccessListener { document ->
                                if (document.exists()) {
                                    val statut = document.getString("statut") ?: ""
                                    // Accepter si statut admin OU si statut vide
                                    if (statut.lowercase() == "admin" || statut.isEmpty()) {
                                        Toast.makeText(this, "Accès administrateur accordé", Toast.LENGTH_SHORT).show()
                                        // Ouvrir ListeSignalementActivity en précisant qu'on est admin
                                        val intent = Intent(this, ListeSignalementActivity::class.java)
                                        intent.putExtra("isAdmin", true)
                                        startActivity(intent)
                                    } else {
                                        Toast.makeText(this, "Vous n'êtes pas autorisé comme admin", Toast.LENGTH_SHORT).show()
                                    }
                                } else {
                                    Toast.makeText(this, "Utilisateur introuvable dans la base", Toast.LENGTH_SHORT).show()
                                }
                            }
                    } else {
                        Toast.makeText(this, "Erreur d'authentification", Toast.LENGTH_SHORT).show()
                    }
                }
                .addOnFailureListener {
                    Toast.makeText(this, "Email ou mot de passe incorrect", Toast.LENGTH_SHORT).show()
                }

            dialog.dismiss()  // ferme le dialogue
        }

        // Bouton Annuler du dialogue
        builder.setNegativeButton("Annuler") { dialog, _ ->
            dialog.cancel()
        }

        builder.show()  // Affiche le dialogue
    }

    // Configure les clics des boutons sur l'écran principal
    private fun setupClickListeners() {
        // Bouton continuer -> va à AuthActivity (page de connexion classique)
        binding.btnContinue.setOnClickListener {
            startActivity(Intent(this, AuthActivity::class.java))
        }

        // Bouton connexion classique par email + mot de passe
        binding.btnCo.setOnClickListener {
            val email = binding.etEmail.text.toString().trim()
            val password = binding.etPassword.text.toString().trim()

            // Validation champs email et mdp
            if (TextUtils.isEmpty(email)) {
                binding.etEmail.error = "Email requis"
                return@setOnClickListener
            }
            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                binding.etEmail.error = "Email invalide"
                return@setOnClickListener
            }
            if (TextUtils.isEmpty(password)) {
                binding.etPassword.error = "Mot de passe requis"
                return@setOnClickListener
            }

            // Tenter connexion Firebase avec email et mdp
            auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        // Si succès, ouvrir HomeActivity puis fermer MainActivity
                        startActivity(Intent(this, HomeActivity::class.java))
                        finish()
                    } else {
                        // Sinon afficher message d'erreur
                        Toast.makeText(this, "Échec de la connexion : ${task.exception?.message}", Toast.LENGTH_SHORT).show()
                    }
                }
        }

        // Bouton continuer en invité : ouvre CameraActivity avec isGuest = true
        binding.btnContinueGuest.setOnClickListener {
            val intent = Intent(this, CameraActivity::class.java)
            intent.putExtra("isGuest", true)
            startActivity(intent)
            finish()
        }

        // Bouton connexion Google : lance le processus Google SignIn
        binding.btnContinueGoogle.setOnClickListener {
            signInWithGoogle()
        }
    }

    // Lance l'intent Google SignIn
    private fun signInWithGoogle() {
        val signInIntent = googleSignInClient.signInIntent
        startActivityForResult(signInIntent, RC_SIGN_IN)
    }

    // Résultat d'une activité lancée (ici pour Google SignIn)
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == RC_SIGN_IN) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(data)
            try {
                // Essaie de récupérer le compte Google connecté
                val account = task.getResult(ApiException::class.java)!!
                // Authentifie avec Firebase en utilisant le token Google
                firebaseAuthWithGoogle(account.idToken!!)
            } catch (e: ApiException) {
                // En cas d'erreur, afficher message
                Toast.makeText(this, "Échec de la connexion Google", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Authentifie Firebase avec token Google en esperant que ca passe au test
    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    user?.let {
                        // Crée un objet Utilisateur avec les infos Google
                        val utilisateur = Utilisateur(
                            id_ut = it.uid,
                            nom_ut = it.displayName?.split(" ")?.lastOrNull() ?: "",
                            prenom_ut = it.displayName?.split(" ")?.firstOrNull() ?: "",
                            adresse_ut = it.email ?: "",
                            email = it.email
                        )

                        // Sauvegarde l'utilisateur dans Firestore (collection "utilisateurs")
                        db.collection("utilisateurs").document(it.uid)
                            .set(utilisateur)
                            .addOnSuccessListener {
                                // Après succès, ouvre HomeActivity
                                startActivity(Intent(this, HomeActivity::class.java))
                                finish()
                            }
                    }
                } else {
                    // En cas d'échec d'authentification Google, message d'erreur
                    Toast.makeText(this, "Échec de l'authentification", Toast.LENGTH_SHORT).show()
                }
            }
    }
}
