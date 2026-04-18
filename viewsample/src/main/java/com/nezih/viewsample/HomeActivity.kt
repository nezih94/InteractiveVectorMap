package com.nezih.viewsample

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity

class HomeActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        findViewById<View>(R.id.cardWorld).setOnClickListener {
            startActivity(Intent(this, WorldActivity::class.java))
        }
        findViewById<View>(R.id.cardTurkey).setOnClickListener {
            startActivity(Intent(this, TurkeyActivity::class.java))
        }
        findViewById<View>(R.id.cardUsa).setOnClickListener {
            startActivity(Intent(this, UsaActivity::class.java))
        }
        findViewById<View>(R.id.cardDashboard).setOnClickListener {
            startActivity(Intent(this, DashboardActivity::class.java))
        }
    }
}
