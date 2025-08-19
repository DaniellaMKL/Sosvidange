package com.ap2.sosvidange

import android.Manifest
import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.icu.text.DateFormat
import android.icu.util.Calendar
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.ap2.sosvidange.R
import com.ap2.sosvidange.Signalement
import com.cloudinary.android.MediaManager
import com.cloudinary.android.callback.ErrorInfo
import com.cloudinary.android.callback.UploadCallback
import com.google.firebase.Firebase
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.database
import com.google.firebase.auth.FirebaseAuth

class CameraActivity : AppCompatActivity() {

    private var imageUri: Uri? = null
    private val cameraRequestId = 1222
    private val RESULT_LOAD_IMAGE = 123
    private val CAMERA_PERMISSION_CODE = 1001
    private val STORAGE_PERMISSION_CODE = 1002

    lateinit var cadrePhoto: ImageView
    private lateinit var database: DatabaseReference
    private lateinit var ptNomVille: EditText
    private lateinit var ptNomQuartier: EditText
    private lateinit var mvCom: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_camera)

        val buttonBack = findViewById<ImageButton>(R.id.buttonBack)
        buttonBack.setOnClickListener {
            val currentUser = FirebaseAuth.getInstance().currentUser
            if (currentUser == null) {
                // Pas connecté, renvoyer vers MainActivity
                val intent = Intent(this, MainActivity::class.java)
                startActivity(intent)
                finish()
            } else {
                // Connecté, renvoyer vers HomeActivity (mon compte)
                val intent = Intent(this, HomeActivity::class.java)
                startActivity(intent)
                finish()
            }
        }



        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        database = Firebase.database.reference

        val btnCamera: Button = findViewById(R.id.buttonCamera)
        val btnGalleryPhone: Button = findViewById(R.id.buttonGalleryPhone)
        ptNomVille = findViewById(R.id.ptNomVille)
        ptNomQuartier = findViewById(R.id.ptNomQuartier)
        mvCom = findViewById(R.id.mvCom)
        val btnEnvoye: Button = findViewById(R.id.btnEnvoye)
        cadrePhoto = findViewById(R.id.imageViewPhoto)

        btnEnvoye.setOnClickListener {
            successMessage(ptNomVille.text.toString())
            successMessage(ptNomQuartier.text.toString())
            successMessage(mvCom.text.toString())
            uploadImageToCloudinary(imageUri)
        }

        btnCamera.setOnClickListener {
            if (checkCameraPermission()) {
                openCamera()
            } else {
                requestCameraPermission()
            }
        }

        btnGalleryPhone.setOnClickListener {
            if (checkStoragePermission()) {
                openGallery()
            } else {
                requestStoragePermission()
            }
        }
    }

    private fun checkCameraPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun requestCameraPermission() {
        ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), CAMERA_PERMISSION_CODE)
    }

    private fun checkStoragePermission(): Boolean {
        // Pour Android 13+ il faut demander READ_MEDIA_IMAGES, sinon READ_EXTERNAL_STORAGE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun requestStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_MEDIA_IMAGES), STORAGE_PERMISSION_CODE)
        } else {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE), STORAGE_PERMISSION_CODE)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when(requestCode) {
            CAMERA_PERMISSION_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    openCamera()
                } else {
                    Toast.makeText(this, "Permission caméra refusée", Toast.LENGTH_SHORT).show()
                }
            }
            STORAGE_PERMISSION_CODE -> {
                if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                    openGallery()
                } else {
                    Toast.makeText(this, "Permission stockage refusée", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun openCamera() {
        val values = ContentValues()
        values.put(MediaStore.Images.Media.TITLE, "New Picture")
        values.put(MediaStore.Images.Media.DESCRIPTION, "From the Camera")
        imageUri = contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)

        if (imageUri == null) {
            errorMessage("Impossible de créer l'URI de l'image")
            return
        }

        val cameraIntent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        cameraIntent.putExtra(MediaStore.EXTRA_OUTPUT, imageUri)
        startActivityForResult(cameraIntent, cameraRequestId)
    }

    private fun openGallery() {
        val intent = Intent(Intent.ACTION_GET_CONTENT)
        intent.type = "image/*"
        startActivityForResult(intent, RESULT_LOAD_IMAGE)
    }

    private fun uploadImageToCloudinary(imageUri: Uri?) {
        if (imageUri == null) {
            errorMessage("Aucune image à uploader")
            return
        }
        MediaManager.get().upload(imageUri)
            .callback(object : UploadCallback {
                override fun onStart(requestId: String?) {}
                override fun onProgress(requestId: String?, bytes: Long, totalBytes: Long) {}
                override fun onSuccess(requestId: String?, resultData: MutableMap<Any?, Any?>?) {
                    successMessage("Image uploadée avec succès")
                    val urlImage = resultData?.get("url") as String?
                    successMessage(urlImage)
                    saveData(urlImage)
                }
                override fun onError(requestId: String?, error: ErrorInfo?) {
                    errorMessage("Echec upload image")
                }
                override fun onReschedule(requestId: String?, error: ErrorInfo?) {}
            }).dispatch()
    }

    @SuppressLint("Range")
    private fun getFileName(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            cursor.use {
                if (cursor != null && cursor.moveToFirst()) {
                    return cursor.getString(cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME))
                }
            }
        }
        return uri.path?.lastIndexOf('/')?.let { uri.path?.substring(it) }
    }

    private fun successMessage(message: String?) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun errorMessage(message: String?) {
        Toast.makeText(this, "Une erreur s'est produite : $message", Toast.LENGTH_LONG).show()
    }

    private fun currentDateTime(): String? {
        val calendar = Calendar.getInstance().time
        return DateFormat.getDateInstance().format(calendar)
    }

    private fun saveData(imageUrl: String?) {
        val nomVille = ptNomVille.text.toString()
        val nomQuartier = ptNomQuartier.text.toString()
        val commentaire = mvCom.text.toString()
        val dateHeure = currentDateTime()
        val id = database.push().key!!

        val currentUser = FirebaseAuth.getInstance().currentUser
        val utilisateurId = currentUser?.uid

        val signalement = Signalement(
            id = id,
            image = imageUrl,
            nomVille = nomVille,
            nomQuartier = nomQuartier,
            commentaire = commentaire,
            dateHeure = dateHeure,
            statut = "En attente",
            utilisateur_id = utilisateurId
        )

        database.child("Signalements").child(id).setValue(signalement)
            .addOnCompleteListener {
                val message = if (utilisateurId != null)
                    "Signalement envoyé avec succès (connecté)"
                else
                    "Signalement anonyme envoyé avec succès"
                successMessage(message)
            }
            .addOnFailureListener { err ->
                errorMessage(err.message)
            }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (resultCode != RESULT_OK) return

        if (requestCode == cameraRequestId) {
            Log.e("CameraActivity", "Camera imageUri: $imageUri")
            cadrePhoto.setImageURI(imageUri)
            if (imageUri != null) {
                successMessage("Image chargée depuis la caméra")
            } else {
                errorMessage("Image caméra introuvable")
            }
        } else if (requestCode == RESULT_LOAD_IMAGE) {
            imageUri = data?.data
            cadrePhoto.setImageURI(imageUri)
            successMessage("Image chargée depuis la galerie")
        }
    }
}
