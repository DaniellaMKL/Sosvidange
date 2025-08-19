package com.ap2.sosvidange

data class Signalement(
    var id: String? = null,
    var image:String?= null,
    var nomVille: String?= null,
    var nomQuartier: String?= null,
    var commentaire: String?=null,
    var dateHeure:String?=null,
    var statut:String?= null,
    var utilisateur_id: String? = null

)
