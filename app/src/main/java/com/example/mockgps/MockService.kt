package com.example.mockgps

import android.app.*
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.*
import android.widget.Toast

class MockService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    private val manager by lazy { getSystemService(LocationManager::class.java) }
    private var lat = 0.0
    private var lng = 0.0

    private val tick = object : Runnable {
        override fun run() {
            for (p in providers) {
                manager.setTestProviderLocation(p, Location(p).apply {
                    latitude = lat
                    longitude = lng
                    accuracy = 5f
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                })
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) { stopSelf(); return START_NOT_STICKY }
        lat = intent.getDoubleExtra("lat", 0.0)
        lng = intent.getDoubleExtra("lng", 0.0)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel("mock", "Mock GPS", NotificationManager.IMPORTANCE_LOW))
        startForeground(1, Notification.Builder(this, "mock")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setContentTitle("กำลังจำลองพิกัด")
            .setContentText("$lat, $lng").build())
        handler.removeCallbacks(tick)
        try {
            for (p in providers) {
                manager.addTestProvider(p, false, false, false, false, true, true, true, 1, 1)
                manager.setTestProviderEnabled(p, true)
            }
            tick.run()
        } catch (e: SecurityException) {
            Toast.makeText(this, "กรุณาเลือกแอพนี้เป็นแอพจำลองตำแหน่งก่อน", Toast.LENGTH_LONG).show()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        for (p in providers) runCatching { manager.removeTestProvider(p) }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
