package com.ap2.sosvidange

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import com.ap2.sosvidange.databinding.ActivityHomeBinding
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.firebase.firestore.FirebaseFirestore

class HomeActivity : AppCompatActivity() {

    // Pour accéder facilement aux éléments du layout
    private lateinit var binding: ActivityHomeBinding

    // Authentification Firebase
    private lateinit var auth: FirebaseAuth

    // Base de données temps réel Firebase
    private lateinit var database: DatabaseReference

    // Adaptateurs pour mes 3 listes de signalements
    private lateinit var adapterEnCours: SignalementAdapter
    private lateinit var adapterUrgent: SignalementAdapter
    private lateinit var adapterHistorique: SignalementAdapter

    // Les 3 listes de signalements
    private val listeEnCours = mutableListOf<Signalement>()
    private val listeUrgent = mutableListOf<Signalement>()
    private val listeHistorique = mutableListOf<Signalement>()

    // Savoir si l’utilisateur est invité ou admin
    private var isGuest = false
    private var isAdmin = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Charger le layout
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialiser Firebase Auth
        auth = FirebaseAuth.getInstance()

        // Initialiser la BDD temps réel
        database = FirebaseDatabase.getInstance().reference

        // Récupérer l’info si c’est un invité
        isGuest = intent.getBooleanExtra("isGuest", false)

        // Vérifier si c’est un admin
        checkIfAdmin { adminStatus ->
            isAdmin = adminStatus

            // Préparer les listes
            setupRecyclerViews()

            // Boutons cliquables
            setupClickListeners()

            // Charger les signalements
            loadSignalements()

            // Mettre à jour le nom affiché
            updateUI()
        }

        // Bouton pour aller à la page de modif/suppression
        binding.btnModifyDelete.setOnClickListener {
            val intent = Intent(this, ModifyDeleteActivity::class.java)
            startActivity(intent)
        }
    }

    // Vérifier si l’utilisateur connecté est admin
    private fun checkIfAdmin(callback: (Boolean) -> Unit) {
        if (isGuest) { // Si invité → pas admin
            callback(false)
            return
        }
        val currentUser = auth.currentUser
        if (currentUser == null) { // Si pas connecté → pas admin
            callback(false)
            return
        }

        // Chercher le rôle dans la base
        database.child("utilisateurs").child(currentUser.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                val role = snapshot.child("role").getValue(String::class.java) ?: ""
                callback(role.equals("admin", ignoreCase = true))
            }
            .addOnFailureListener {
                callback(false)
            }
    }

    // Afficher le nom et prénom de l’utilisateur
    private fun updateUI() {
        if (isGuest) { // Si invité → texte par défaut
            binding.tvUserName.text = "Utilisateur Invité"
        } else {
            val currentUser = auth.currentUser
            currentUser?.let { user ->
                FirebaseFirestore.getInstance()
                    .collection("utilisateurs")
                    .document(user.uid)
                    .get()
                    .addOnSuccessListener { document ->
                        if (document != null && document.exists()) {
                            val nom = document.getString("nom_ut") ?: ""
                            val prenom = document.getString("prenom_ut") ?: ""
                            binding.tvUserName.text = "$prenom $nom"
                        }
                    }
            }
        }
    }

    // Préparer les RecyclerViews
    private fun setupRecyclerViews() {
        adapterEnCours = SignalementAdapter(listeEnCours, isAdmin)
        adapterUrgent = SignalementAdapter(listeUrgent, isAdmin)
        adapterHistorique = SignalementAdapter(listeHistorique, isAdmin)

        // Liste "En cours"
        binding.recyclerEnCours.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerEnCours.adapter = adapterEnCours

        // Liste "Urgent"
        binding.recyclerTraites.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerTraites.adapter = adapterUrgent

        // Liste "Historique"
        binding.recyclerHistorique.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        binding.recyclerHistorique.adapter = adapterHistorique
    }

    // Charger les signalements depuis Firebase
    private fun loadSignalements() {
        database.child("Signalements").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                // Vider les listes avant de recharger
                listeEnCours.clear()
                listeUrgent.clear()
                listeHistorique.clear()

                // Parcourir tous les signalements
                for (data in snapshot.children) {
                    val signalement = data.getValue(Signalement::class.java)
                    signalement?.let {
                        it.id = data.key // Sauvegarder l’ID

                        val isAnonymous = isGuest && it.utilisateur_id == null
                        val isOwner = !isGuest && it.utilisateur_id == auth.currentUser?.uid

                        // Montrer si anonyme, propriétaire ou admin
                        if (isAnonymous || isOwner || isAdmin) {
                            when (it.statut?.lowercase()) {
                                "en cours", "en attente" -> listeEnCours.add(it) // "En attente" traité comme "En cours"
                                "urgent" -> listeUrgent.add(it)
                                "traite", "traité" -> listeHistorique.add(it)
                            }
                        }
                    }
                }

                // Rafraîchir l’affichage
                adapterEnCours.notifyDataSetChanged()
                adapterUrgent.notifyDataSetChanged()
                adapterHistorique.notifyDataSetChanged()

                // Mettre à jour les stats
                updateStatistics()
            }

            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@HomeActivity, "Erreur de chargement: ${error.message}", Toast.LENGTH_SHORT).show()
            }
        })
    }

    // Mettre à jour les stats affichées
    private fun updateStatistics() {
        binding.tvSignalements.text = (listeEnCours.size + listeUrgent.size + listeHistorique.size).toString()
        binding.tvEnCours.text = listeEnCours.size.toString()
        binding.tvTraites.text = listeUrgent.size.toString()
    }

    // Gérer les clics sur les boutons
    private fun setupClickListeners() {
        // Bouton pour ajouter un signalement
        binding.fabAddSignalement.setOnClickListener {
            val intent = Intent(this, CameraActivity::class.java)
            intent.putExtra("isGuest", isGuest)
            startActivity(intent)
        }

        // Bouton pour se déconnecter
        binding.btnLogout.setOnClickListener {
            if (isGuest) {
                finish() // Juste fermer si invité
            } else {
                auth.signOut()
                val intent = Intent(this, MainActivity::class.java)
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                startActivity(intent)
            }
        }
    }
}
