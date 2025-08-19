package com.ap2.sosvidange

import android.content.res.ColorStateList
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import coil3.load
import com.google.firebase.database.FirebaseDatabase

class SignalementAdapter(
    private val signalements: List<Signalement>,
    private val isAdmin: Boolean
) : RecyclerView.Adapter<SignalementAdapter.SignalementViewHolder>() {

    class SignalementViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imageView: ImageView = view.findViewById(R.id.signalement_image)
        val nomVille: TextView = view.findViewById(R.id.tvNomVille)
        val nomQuartier: TextView = view.findViewById(R.id.tvNomQuartier)
        val commentaire: TextView = view.findViewById(R.id.tvCom)
        val dateHeure: TextView = view.findViewById(R.id.tvDateHeure)
        val etat: TextView = view.findViewById(R.id.tvEtat)
        val btnChangeStatus: ImageView = view.findViewById(R.id.btnChangeStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SignalementViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.activity_signalement, parent, false)
        return SignalementViewHolder(view)
    }

    override fun onBindViewHolder(holder: SignalementViewHolder, position: Int) {
        val signalement = signalements[position]

        // Charger l'image avec Coil (HTTPS sécurisé)
        holder.imageView.load(signalement.image?.replace("http://", "https://"))

        // Remplir les champs
        holder.nomVille.text = signalement.nomVille
        holder.nomQuartier.text = signalement.nomQuartier
        holder.commentaire.text = signalement.commentaire
        holder.dateHeure.text = signalement.dateHeure

        // Statut actuel
        val statut = signalement.statut ?: "Non défini"
        holder.etat.text = statut
        holder.etat.backgroundTintList = getCouleurStatut(statut)

        // Bouton de changement de statut visible uniquement pour admin
        if (isAdmin) {
            holder.btnChangeStatus.visibility = View.VISIBLE
            holder.btnChangeStatus.setOnClickListener {
                val newStatus = getNextStatus(statut)
                updateSignalementStatus(signalement.id, newStatus)
                holder.etat.text = newStatus
                holder.etat.backgroundTintList = getCouleurStatut(newStatus)
            }
        } else {
            holder.btnChangeStatus.visibility = View.GONE
        }
    }

    override fun getItemCount(): Int = signalements.size

    /** Retourne la couleur associée au statut **/
    private fun getCouleurStatut(statut: String): ColorStateList {
        return when (statut.trim().lowercase()) {
            "urgent" -> ColorStateList.valueOf(Color.RED)
            "en cours", "en attente" -> ColorStateList.valueOf(Color.parseColor("#FFA000")) // Orange
            "traite", "traité" -> ColorStateList.valueOf(Color.parseColor("#388E3C")) // Vert
            else -> ColorStateList.valueOf(Color.GRAY)
        }
    }

    /** Détermine le statut suivant **/
    private fun getNextStatus(current: String): String {
        return when (current.trim().lowercase()) {
            "en cours", "en attente" -> "Urgent"
            "urgent" -> "Traité"
            "traite", "traité" -> "En cours"
            else -> "En cours"
        }
    }

    /** Met à jour le statut dans Firebase **/
    private fun updateSignalementStatus(signalementId: String?, newStatus: String) {
        signalementId?.let {
            FirebaseDatabase.getInstance()
                .getReference("Signalements")
                .child(it)
                .child("statut")
                .setValue(newStatus)
        }
    }
}
