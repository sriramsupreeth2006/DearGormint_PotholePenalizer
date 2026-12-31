package com.example

import android.app.Application
import com.example.data.RideRepository
import com.example.data.SettingsRepository
import com.example.data.local.RideDatabase
import com.example.pdf.InvoicePdfGenerator
import org.osmdroid.config.Configuration
import java.io.File

class DearGormintApp : Application() {
    lateinit var settingsRepository: SettingsRepository
        private set
    lateinit var rideDatabase: RideDatabase
        private set
    lateinit var rideRepository: RideRepository
        private set
    lateinit var invoicePdfGenerator: InvoicePdfGenerator
        private set

    override fun onCreate() {
        super.onCreate()
        settingsRepository = SettingsRepository(this)
        rideDatabase = RideDatabase.getInstance(this)
        rideRepository = RideRepository(this, rideDatabase.rideDao())
        invoicePdfGenerator = InvoicePdfGenerator(this)

        // Configure osmdroid for local tile caching without requiring external storage permissions
        val osmConfig = Configuration.getInstance()
        osmConfig.userAgentValue = "$packageName/1.0"
        val basePath = File(cacheDir, "osmdroid").apply { mkdirs() }
        osmConfig.osmdroidBasePath = basePath
        osmConfig.osmdroidTileCache = File(basePath, "tiles").apply { mkdirs() }
    }
}
