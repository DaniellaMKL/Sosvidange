package com.ap2.sosvidange

import android.app.Application
import com.cloudinary.android.MediaManager

class CloudinaryApplication: Application() {

    override fun onCreate() {
        super.onCreate()

        val config= hashMapOf<String, String>()
        config["cloud_name"] = "dlvjnbg6g"
        config["api_key"] = "649724756585156"
        config["api_secret"] = "iNN41fUnTcOJDPBa0aP0U5CB0DE"
        config["secure"] = "true"

        MediaManager.init(this, config)
    }
}