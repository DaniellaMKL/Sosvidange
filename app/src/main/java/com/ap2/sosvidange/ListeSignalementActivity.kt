package com.ap2.sosvidange

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

// ici c'est la page de admin il se connecte avec la fenetre cachee
class ListeSignalementActivity : AppCompatActivity() {

    // Référence vers Firebase Realtime Database pour accéder aux signalements
    private lateinit var databaseReference: DatabaseReference

    // Liste complète de signalements récupérée depuis Firebase
    private lateinit var signalementArrayList: ArrayList<Signalement>

    // Liste filtrée selon recherche et filtre appliqués
    private lateinit var filteredList: ArrayList<Signalement>

    // Adaptateur pour la RecyclerView (affiche la liste)
    private lateinit var adapter: SignalementAdapter

    // TextViews pour afficher les statistiques (total, urgent, en cours, traités)
    private lateinit var totalSignalementsTV: TextView
    private lateinit var urgentSignalementsTV: TextView
    private lateinit var enCoursSignalementsTV: TextView
    private lateinit var traitesSignalementsTV: TextView

    // Barre d'outils en haut de l'écran
    private lateinit var toolbar: MaterialToolbar

    // Champ de recherche (EditText)
    private lateinit var searchEditText: TextInputEditText

    // Bouton pour appliquer un filtre sur les statuts
    private lateinit var filterButton: MaterialButton

    // Bouton flottant pour ajouter un nouveau signalement
    private lateinit var fabAddSignalement: FloatingActionButton

    // Booléen pour savoir si l'utilisateur est admin ou pas (mode affichage / actions)
    private var isAdmin: Boolean = false

    // Statut de filtre actuel ("Tous" par défaut)
    private var currentFilter: String = "Tous" // Filtre actuel

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // le layout activity_liste_signalement.xml de l'activité
        setContentView(R.layout.activity_liste_signalement)

        // Je récupère les vues depuis le layout
        toolbar = findViewById(R.id.toolbar)
        searchEditText = findViewById(R.id.searchEditText)
        filterButton = findViewById(R.id.filterButton)
       // fabAddSignalement = findViewById(R.id.fabAddSignalement) // bouton flottant

        // bouton retour
        toolbar.setNavigationOnClickListener {
            // Au clic, je reviens à MainActivity et ferme celle-ci
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
            finish()
        }



        // Je récupère l'info "isAdmin" passée par l'activité précédente
        isAdmin = intent.getBooleanExtra("isAdmin", false)

        // Je récupère les TextViews qui affichent les stats en haut
        totalSignalementsTV = findViewById(R.id.totalSignalements)
        urgentSignalementsTV = findViewById(R.id.urgentSignalements)
        enCoursSignalementsTV = findViewById(R.id.enCoursSignalements)
        traitesSignalementsTV = findViewById(R.id.traitesSignalements)

        // Je récupère la référence Firebase vers la collection "Signalements"
        databaseReference = FirebaseDatabase.getInstance().getReference("Signalements")

        // Je configure le RecyclerView et son layout manager vertical (liste classique)
        val recyclerView: RecyclerView = findViewById(R.id.recyclerViewSignalements)
        recyclerView.layoutManager = LinearLayoutManager(this)

        // initialisation de mes listes vides (complète + filtrée)
        signalementArrayList = arrayListOf()
        filteredList = arrayListOf()

        // Je récupère l'utilisateur courant Firebase et affiche son email dans la toolbar
        val user = FirebaseAuth.getInstance().currentUser
        toolbar.title = user?.email ?: "Administrateur"

        // J'initialise mon adaptateur avec la liste filtrée et si c'est admin ou pas
        adapter = SignalementAdapter(filteredList, isAdmin)
        recyclerView.adapter = adapter

        // ici c'est pour la recherche texte
        setupSearch()

        // le bouton filtre pour afficher le dialogue de sélection
        setupFilter()

        // Je lance la récupération des signalements depuis Firebase
        fetchSignalementsFromFirebase()
    }

    /** Configure la recherche texte */
    private fun setupSearch() {
        searchEditText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s.toString().trim().lowercase()
                applySearchAndFilter(query, currentFilter)
            }
        })
    }

    /** Configure le bouton de filtre pour afficher le dialogue */
    private fun setupFilter() {
        filterButton.setOnClickListener {
            showFilterDialog()
        }
    }

    /** Affiche un dialogue avec choix unique parmi les statuts disponibles */
    private fun showFilterDialog() {
        val filterOptions = arrayOf("Tous", "Urgent", "En cours", "Traité", "En attente")

        AlertDialog.Builder(this)
            .setTitle("Filtrer par statut")
            .setSingleChoiceItems(filterOptions, getFilterIndex(currentFilter)) { dialog, which ->
                currentFilter = filterOptions[which]
                filterButton.text = "Filtre: $currentFilter"
                val searchQuery = searchEditText.text.toString().trim().lowercase()
                applySearchAndFilter(searchQuery, currentFilter)
                dialog.dismiss()
            }
            .setNegativeButton("Annuler", null)
            .show()
    }

    /** Retourne l'index dans la liste des filtres du filtre actuel */
    private fun getFilterIndex(filter: String): Int {
        return when (filter) {
            "Tous" -> 0
            "Urgent" -> 1
            "En cours" -> 2
            "Traité" -> 3
            "En attente" -> 4
            else -> 0
        }
    }

    /** Applique recherche texte + filtre statut à la liste complète */
    @SuppressLint("NotifyDataSetChanged")
    private fun applySearchAndFilter(searchQuery: String, filter: String) {
        filteredList.clear()

        for (signalement in signalementArrayList) {
            val matchesFilter = when (filter) {
                "Tous" -> true
                "Urgent" -> signalement.statut?.lowercase() == "urgent"
                "En cours" -> signalement.statut?.lowercase() in listOf("en cours", "en_cours")
                "Traité" -> signalement.statut?.lowercase() in listOf("traite", "traité")
                "En attente" -> signalement.statut?.lowercase() in listOf("en_attente", "en attente")
                else -> true
            }

            val matchesSearch = if (searchQuery.isEmpty()) {
                true
            } else {
                signalement.nomVille?.lowercase()?.contains(searchQuery) == true ||
                        signalement.nomQuartier?.lowercase()?.contains(searchQuery) == true ||
                        signalement.commentaire?.lowercase()?.contains(searchQuery) == true ||
                        signalement.statut?.lowercase()?.contains(searchQuery) == true
            }

            if (matchesFilter && matchesSearch) {
                filteredList.add(signalement)
            }
        }

        adapter.notifyDataSetChanged()
        updateDisplayedStats()
    }

    /** Mets à jour les compteurs affichés selon la liste filtrée */
    private fun updateDisplayedStats() {
        var total = filteredList.size
        var urgent = 0
        var enCours = 0
        var traites = 0

        for (signalement in filteredList) {
            when (signalement.statut?.lowercase()) {
                "urgent" -> urgent++
                "en cours", "en_attente", "en_cours" -> enCours++
                "traite", "traité" -> traites++
            }
        }

        totalSignalementsTV.text = total.toString()
        urgentSignalementsTV.text = urgent.toString()
        enCoursSignalementsTV.text = enCours.toString()
        traitesSignalementsTV.text = traites.toString()
    }

    /** Charge les signalements depuis Firebase et lance mise à jour des listes */
    private fun fetchSignalementsFromFirebase() {
        val query = databaseReference.limitToFirst(100)

        query.addValueEventListener(object : ValueEventListener {
            @SuppressLint("NotifyDataSetChanged")
            override fun onDataChange(snapshot: DataSnapshot) {
                signalementArrayList.clear()

                if (snapshot.exists()) {
                    for (dataSnapshot in snapshot.children) {
                        val signalement = dataSnapshot.getValue(Signalement::class.java)
                        signalement?.let {
                            it.id = dataSnapshot.key
                            signalementArrayList.add(it)
                        }
                    }
                }

                val searchQuery = searchEditText.text.toString().trim().lowercase()
                applySearchAndFilter(searchQuery, currentFilter)
            }

            override fun onCancelled(error: DatabaseError) {
                // gestion erreur
            }
        })
    }

    /** Quand l'utilisateur appuie sur retour */
    override fun onBackPressed() {
        super.onBackPressed()
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
        finish()
    }
}
