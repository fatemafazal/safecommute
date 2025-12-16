package com.example.safecommute_app

import android.media.MediaPlayer
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/**
 * FakeCallActivity - Displays a fake incoming call screen
 * This activity simulates an incoming call UI for safety purposes
 * No real phone call APIs are used
 */
class FakeCallActivity : AppCompatActivity() {

    // UI Components
    private lateinit var btnAccept: LinearLayout
    private lateinit var btnDecline: LinearLayout
    private lateinit var btnMute: LinearLayout
    private lateinit var btnMessage: LinearLayout

    // Ringtone for playing ringtone sound
    private var ringtone: Ringtone? = null
    private var isMuted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_fake_call)

        // Initialize UI components
        initializeViews()

        // Set up button listeners
        setupButtonListeners()

        // Set up back button handler
        setupBackButtonHandler()

        // Start playing ringtone
        startRingtone()
    }
    
    /**
     * Set up back button handler to stop ringtone and close activity
     */
    private fun setupBackButtonHandler() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                stopRingtone()
                finish()
            }
        })
    }

    /**
     * Initialize all view references
     */
    private fun initializeViews() {
        btnAccept = findViewById(R.id.btnAccept)
        btnDecline = findViewById(R.id.btnDecline)
        btnMute = findViewById(R.id.btnMute)
        btnMessage = findViewById(R.id.btnMessage)
    }

    /**
     * Set up click listeners for all buttons
     */
    private fun setupButtonListeners() {
        // Accept button - Stop ringtone and show toast
        btnAccept.setOnClickListener {
            // Stop ringtone immediately
            stopRingtone()
            
            // Show toast message
            Toast.makeText(
                this,
                "Call connected",
                Toast.LENGTH_SHORT
            ).show()
            
            // Keep activity open to show "connected" state
        }

        // Decline button - Stop ringtone and close activity
        btnDecline.setOnClickListener {
            // Stop ringtone immediately
            stopRingtone()
            
            // Close the activity
            finish()
        }

        // Mute button - Toggle ringtone volume
        btnMute.setOnClickListener {
            toggleMute()
        }

        // Message button - Show toast (placeholder functionality)
        btnMessage.setOnClickListener {
            Toast.makeText(
                this,
                "Send message",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    /**
     * Start playing ringtone when activity opens
     * Uses system default ringtone
     */
    private fun startRingtone() {
        try {
            // Stop any existing ringtone first
            stopRingtone()
            
            // Get system default ringtone URI
            val ringtoneUri: Uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            
            // Get Ringtone instance
            ringtone = RingtoneManager.getRingtone(this, ringtoneUri)
            ringtone?.let {
                // Set stream type
                it.streamType = android.media.AudioManager.STREAM_RING
                // Start playing
                it.play()
            }
        } catch (e: Exception) {
            // Handle error - ringtone may not be available on all devices
            e.printStackTrace()
        }
    }

    /**
     * Stop playing ringtone
     */
    private fun stopRingtone() {
        try {
            ringtone?.let {
                if (it.isPlaying) {
                    it.stop()
                }
            }
            ringtone = null
        } catch (e: Exception) {
            e.printStackTrace()
            ringtone = null
        }
    }

    /**
     * Toggle mute state - mutes/unmutes the ringtone
     */
    private fun toggleMute() {
        isMuted = !isMuted
        
        ringtone?.let {
            if (isMuted) {
                // Mute ringtone by stopping it
                if (it.isPlaying) {
                    it.stop()
                }
                Toast.makeText(
                    this,
                    "Ringer muted",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                // Unmute ringtone by playing it again
                if (!it.isPlaying) {
                    it.play()
                }
                Toast.makeText(
                    this,
                    "Ringer unmuted",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    override fun onPause() {
        super.onPause()
        // Optionally pause ringtone when activity is paused
        // Uncomment if you want ringtone to stop when screen goes off
        // stopRingtone()
    }

    override fun onDestroy() {
        super.onDestroy()
        // Always stop and release ringtone when activity is destroyed
        stopRingtone()
    }
}

