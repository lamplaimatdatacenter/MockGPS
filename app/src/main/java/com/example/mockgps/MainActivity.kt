package com.example.mockgps

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.widget.*

class MainActivity : Activity() {
    private var pending: LocationListener? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        fun field(label: String, value: String) = EditText(this).apply {
            hint = label
            setText(value)
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
            box.addView(TextView(this@MainActivity).apply { text = label })
            box.addView(this)
        }
        fun button(label: String, action: () -> Unit) = box.addView(Button(this).apply {
            text = label
            setOnClickListener { action() }
        })
        val lat = field("ละติจูด", "13.7563")
        val lng = field("ลองจิจูด", "100.5018")

        button("เริ่มจำลองพิกัด") {
            val a = lat.text.toString().toDoubleOrNull()
            val o = lng.text.toString().toDoubleOrNull()
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                askPermissions()
            } else if (a == null || o == null || a !in -90.0..90.0 || o !in -180.0..180.0) {
                Toast.makeText(this, "พิกัดไม่ถูกต้อง", Toast.LENGTH_SHORT).show()
            } else {
                startForegroundService(Intent(this, MockService::class.java)
                    .putExtra("lat", a).putExtra("lng", o))
            }
        }
        button("หยุด") { stopService(Intent(this, MockService::class.java)) }
        button("เปิดตัวเลือกนักพัฒนา") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))
        }
        val name = EditText(this).apply { hint = "ชื่อจุด เช่น บ้าน" }
        box.addView(name)
        val prefs = getSharedPreferences("places", MODE_PRIVATE)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun refresh() {
            list.removeAllViews()
            for ((key, value) in prefs.all.toSortedMap()) {
                list.addView(Button(this).apply {
                    text = "$key  ($value)"
                    isAllCaps = false
                    setOnClickListener {
                        val parts = value.toString().split(",")
                        lat.setText(parts[0])
                        lng.setText(parts[1])
                        name.setText(key)
                    }
                    setOnLongClickListener {
                        AlertDialog.Builder(this@MainActivity)
                            .setMessage("ลบจุด $key ?")
                            .setPositiveButton("ลบ") { _, _ ->
                                prefs.edit().remove(key).apply()
                                refresh()
                            }
                            .setNegativeButton("ยกเลิก", null)
                            .show()
                        true
                    }
                })
            }
        }
        button("บันทึกจุดนี้") {
            val key = name.text.toString().trim()
            val a = lat.text.toString().toDoubleOrNull()
            val o = lng.text.toString().toDoubleOrNull()
            if (key.isEmpty() || a == null || o == null || a !in -90.0..90.0 || o !in -180.0..180.0) {
                Toast.makeText(this, "กรุณาใส่ชื่อและพิกัดให้ถูกต้อง", Toast.LENGTH_SHORT).show()
            } else {
                prefs.edit().putString(key, "$a,$o").apply()
                refresh()
            }
        }
        button("มาร์กตำแหน่งที่ยืนอยู่") {
            val base = name.text.toString().trim().replace(Regex(" [0-9]+$"), "")
            if (base.isEmpty()) {
                Toast.makeText(this, "กรุณาตั้งชื่อจุดก่อน", Toast.LENGTH_SHORT).show()
            } else if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
                askPermissions()
            } else {
                stopService(Intent(this, MockService::class.java))
                Toast.makeText(this, "กำลังหาตำแหน่ง ยืนนิ่งๆ สักครู่", Toast.LENGTH_LONG).show()
                val gps = getSystemService(LocationManager::class.java)
                pending?.let { gps.removeUpdates(it) }
                val listener = object : LocationListener {
                    override fun onLocationChanged(loc: Location) {
                        gps.removeUpdates(this)
                        var n = 1
                        while (prefs.contains("$base $n")) n++
                        prefs.edit().putString("$base $n", "${loc.latitude},${loc.longitude}").apply()
                        lat.setText(loc.latitude.toString())
                        lng.setText(loc.longitude.toString())
                        refresh()
                        Toast.makeText(this@MainActivity,
                            "บันทึก $base $n (คลาดเคลื่อนราว ${loc.accuracy.toInt()} ม.)",
                            Toast.LENGTH_LONG).show()
                    }
                    override fun onStatusChanged(p: String?, status: Int, extras: Bundle?) {}
                    override fun onProviderEnabled(p: String) {}
                    override fun onProviderDisabled(p: String) {}
                }
                pending = listener
                // รอให้ตัวจำลองหยุดสนิทก่อนอ่านตำแหน่งจริง
                Handler(Looper.getMainLooper()).postDelayed({
                    if (pending === listener) {
                        gps.requestLocationUpdates(LocationManager.GPS_PROVIDER, 0L, 0f, listener)
                    }
                }, 1500)
            }
        }
        box.addView(TextView(this).apply { text = "จุดที่บันทึกไว้ (แตะเพื่อเลือก กดค้างเพื่อลบ)" })
        box.addView(list)
        refresh()
        setContentView(ScrollView(this).apply { addView(box) })
        askPermissions()
    }

    override fun onDestroy() {
        pending?.let { getSystemService(LocationManager::class.java).removeUpdates(it) }
        pending = null
        super.onDestroy()
    }

    private fun askPermissions() = requestPermissions(arrayOf(
        Manifest.permission.ACCESS_FINE_LOCATION,
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.POST_NOTIFICATIONS), 1)
}
