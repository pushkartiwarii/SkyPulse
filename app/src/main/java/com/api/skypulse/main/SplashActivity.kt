package com.api.skypulse.main

import android.animation.Animator // Added import
import android.content.Intent
import android.os.Bundle
// Handler and Looper imports are no longer needed
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.api.skypulse.R
import com.airbnb.lottie.LottieAnimationView // Added import

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activitysplash)

        // Apply window insets to the root view
        // Assuming your root view in activitysplash.xml has the id "main"
        val rootView = findViewById<View>(R.id.main) // Or android.R.id.content if no specific ID
        if (rootView != null) {
            ViewCompat.setOnApplyWindowInsetsListener(rootView) { view, windowInsets ->
                val insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars())
                view.setPadding(insets.left, insets.top, insets.right, insets.bottom)
                WindowInsetsCompat.CONSUMED
            }
        }

        val lottieAnimationView = findViewById<LottieAnimationView>(R.id.lottieAnimationView)
        lottieAnimationView.addAnimatorListener(object : Animator.AnimatorListener {
            override fun onAnimationStart(animation: Animator) {
                // You can add logic here if needed when animation starts
            }

            override fun onAnimationEnd(animation: Animator) {
                // Animation finished, navigate to MainActivity
                val intent = Intent(this@SplashActivity, MainActivity::class.java)
                startActivity(intent)
                finish() // Finish SplashActivity so the user can't navigate back to it
            }

            override fun onAnimationCancel(animation: Animator) {
                // You can add logic here if needed when animation is cancelled
            }

            override fun onAnimationRepeat(animation: Animator) {
                // This won't be called since lottie_loop is false
            }
        })

        // Removed the Handler based navigation:
        // Handler(Looper.getMainLooper()).postDelayed({
        //     val intent = Intent(this, MainActivity::class.java)
        //     startActivity(intent)
        //     finish()
        // }, 3000)
    }
}