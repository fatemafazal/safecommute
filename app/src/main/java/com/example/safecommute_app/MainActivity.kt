package com.example.safecommute_app

import android.Manifest
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.SensorManager
import android.location.Location
import android.os.Build
import android.os.Bundle
import android.os.CountDownTimer
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.telephony.SmsManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices

class MainActivity : AppCompatActivity() {
    
    // SOS button reference
    private lateinit var btnSOS: Button
    
    // Countdown timer for SOS dialog
    private var countDownTimer: CountDownTimer? = null
    
    // AlertDialog reference for countdown
    private var countdownDialog: AlertDialog? = null
    
    // FusedLocationProviderClient for location services
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    
    // Permission request launcher for location permission
    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Permission granted, fetch location
            getLastKnownLocation()
        } else {
            // Permission denied, show error message
            Toast.makeText(
                this,
                "Location permission is required for SOS functionality",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    
    // Permission request launcher for SMS permission
    private val smsPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Permission granted, retry sending SOS with stored coordinates
            pendingLatitude?.let { lat ->
                pendingLongitude?.let { lon ->
                    sendSOS(lat, lon)
                }
            }
        } else {
            // Permission denied, show error message
            Toast.makeText(
                this,
                "SMS permission is required to send SOS alerts",
                Toast.LENGTH_LONG
            ).show()
            // Clear pending coordinates
            pendingLatitude = null
            pendingLongitude = null
        }
    }
    
    // Permission request launcher for audio recording permission
    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            // Permission granted, start voice recognition
            startVoiceRecognition()
        } else {
            // Permission denied, show error message
            Toast.makeText(
                this,
                "Microphone permission is required for voice command detection",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    
    // Emergency contacts list - phone numbers to send SOS alerts to
    // TODO: Make this configurable through app settings
    private val emergencyContacts = listOf(
        "+1234567890",  // Replace with actual emergency contact numbers
        "+0987654321"   // Add more contacts as needed
    )
    
    // Store location coordinates for retry after permission grant
    private var pendingLatitude: Double? = null
    private var pendingLongitude: Double? = null
    
    // Shake detector for triggering SOS via phone shake
    private var shakeDetector: ShakeDetector? = null
    
    // Speech recognizer for voice command detection
    private var speechRecognizer: SpeechRecognizer? = null
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_main)
        
        // Handle edge-to-edge insets
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }
        
        // Initialize FusedLocationProviderClient
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        
        // Initialize SOS button
        initializeSOSButton()
        
        // Initialize fake call button
        initializeFakeCallButton()
        
        // Initialize navigation tabs
        initializeNavigationTabs()
        
        // Initialize shake detector
        initializeShakeDetector()
        
        // Initialize voice recognition
        initializeVoiceRecognition()
    }
    
    override fun onResume() {
        super.onResume()
        // Start shake detection when activity is visible
        shakeDetector?.start()
        
        // Start voice recognition when activity is visible
        startVoiceRecognition()
    }
    
    override fun onPause() {
        super.onPause()
        // Stop shake detection when activity is paused to save battery
        shakeDetector?.stop()
        
        // Stop voice recognition when activity is paused to save battery
        stopVoiceRecognition()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        
        // Clean up countdown timer to prevent memory leaks
        countDownTimer?.cancel()
        countDownTimer = null
        
        // Dismiss dialog if still showing
        countdownDialog?.dismiss()
        countdownDialog = null
        
        // Stop and clean up shake detector
        shakeDetector?.stop()
        shakeDetector = null
        
        // Stop and clean up speech recognizer
        stopVoiceRecognition()
        speechRecognizer?.destroy()
        speechRecognizer = null
    }
    
    /**
     * Initialize the SOS button and set up click listener
     */
    private fun initializeSOSButton() {
        btnSOS = findViewById(R.id.btnSOS)
        
        // Set click listener to trigger SOS functionality
        btnSOS.setOnClickListener {
            triggerSOS()
        }
    }
    
    /**
     * Initialize the Fake Call button and set up click listener
     * Opens FakeCallActivity when clicked
     */
    private fun initializeFakeCallButton() {
        val btnFakeCall: LinearLayout = findViewById(R.id.btnFakeCall)
        
        // Set click listener to open Fake Call screen
        btnFakeCall.setOnClickListener {
            val intent = Intent(this, FakeCallActivity::class.java)
            startActivity(intent)
        }
    }
    
    /**
     * Initialize navigation tabs and set up click listeners
     */
    private fun initializeNavigationTabs() {
        // AI Tab - Open AI Chat Activity
        findViewById<LinearLayout>(R.id.navAI).setOnClickListener {
            val intent = Intent(this, AIChatActivity::class.java)
            startActivity(intent)
        }
        
        // Other tabs can be set up here when needed
        // Home tab stays on MainActivity (no action needed)
        // Track and Contacts tabs can be implemented later
    }
    
    /**
     * Initialize shake detector for triggering SOS via phone shake gesture
     * Shake detection will call triggerSOS() when a shake is detected
     */
    private fun initializeShakeDetector() {
        val sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        
        // Create ShakeDetector with callback to triggerSOS()
        shakeDetector = ShakeDetector(sensorManager) {
            // Callback called when shake is detected
            triggerSOS()
        }
        
        // Note: shakeDetector.start() is called in onResume()
        // and shakeDetector.stop() is called in onPause() for battery efficiency
    }
    
    /**
     * Initialize voice recognition for detecting "help me" voice command
     * Sets up SpeechRecognizer with RecognitionListener to detect keyword
     */
    private fun initializeVoiceRecognition() {
        // Check if SpeechRecognizer is available on device
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(
                this,
                "Speech recognition is not available on this device",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        
        // Create SpeechRecognizer instance
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        
        // Set up RecognitionListener to handle speech recognition events
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                // Ready to listen for speech
            }
            
            override fun onBeginningOfSpeech() {
                // User started speaking
            }
            
            override fun onRmsChanged(rmsdB: Float) {
                // Sound level changed (not used in simple implementation)
            }
            
            override fun onBufferReceived(buffer: ByteArray?) {
                // Audio buffer received (not used in simple implementation)
            }
            
            override fun onEndOfSpeech() {
                // User finished speaking
            }
            
            override fun onError(error: Int) {
                // Error occurred during recognition
                // Restart listening if it's a temporary error
                when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // Restart listening for continuous detection
                        startVoiceRecognition()
                    }
                }
            }
            
            override fun onResults(results: Bundle?) {
                // Recognition results received
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                
                if (matches != null && matches.isNotEmpty()) {
                    // Check each recognized phrase for "help me" keyword
                    for (phrase in matches) {
                        val lowerPhrase = phrase.lowercase()
                        if (lowerPhrase.contains("help me")) {
                            // "Help me" detected - trigger SOS
                            triggerSOS()
                            return
                        }
                    }
                }
                
                // "Help me" not found, continue listening
                startVoiceRecognition()
            }
            
            override fun onPartialResults(partialResults: Bundle?) {
                // Partial results received (not used in simple implementation)
            }
            
            override fun onEvent(eventType: Int, params: Bundle?) {
                // Event occurred (not used in simple implementation)
            }
        })
        
        // Start voice recognition (permission will be checked in startVoiceRecognition())
        // Note: startVoiceRecognition() is called in onResume()
    }
    
    /**
     * Start listening for voice commands
     * Checks RECORD_AUDIO permission before starting recognition
     */
    private fun startVoiceRecognition() {
        // Check if RECORD_AUDIO permission is granted
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Permission granted, start recognition
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
                }
                
                try {
                    speechRecognizer?.startListening(intent)
                } catch (e: Exception) {
                    // Handle error silently or restart after delay
                    e.printStackTrace()
                }
            }
            else -> {
                // Permission not granted, request it
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }
    
    /**
     * Stop listening for voice commands
     */
    private fun stopVoiceRecognition() {
        try {
            speechRecognizer?.stopListening()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
    
    /**
     * Main SOS trigger function
     * Called when SOS button is clicked
     * Shows a 10-second countdown dialog with cancel option
     */
    private fun triggerSOS() {
        // Create AlertDialog builder
        val builder = AlertDialog.Builder(this)
        builder.setTitle("SOS Alert")
        
        // Initial countdown message
        builder.setMessage("Sending SOS in 10 seconds")
        
        // Set dialog as non-cancelable (user must click Cancel button)
        builder.setCancelable(false)
        
        // Add Cancel button
        builder.setNegativeButton("Cancel SOS") { dialog, _ ->
            // Stop the countdown timer if it's running
            countDownTimer?.cancel()
            countDownTimer = null
            
            // Dismiss the dialog
            dialog.dismiss()
            countdownDialog = null
        }
        
        // Create and show the dialog
        countdownDialog = builder.create()
        countdownDialog?.show()
        
        // Start the 10-second countdown timer
        startSOSCountdown()
    }
    
    /**
     * Start countdown before sending SOS alert
     * Provides user with opportunity to cancel if triggered accidentally
     * Updates dialog message every second and calls fetchCurrentLocation() when finished
     */
    private fun startSOSCountdown() {
        // Create a 10-second countdown timer that ticks every 1 second
        countDownTimer = object : CountDownTimer(10000, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                // Calculate remaining seconds
                val secondsRemaining = (millisUntilFinished / 1000).toInt()
                
                // Update the dialog message with current countdown
                countdownDialog?.setMessage("Sending SOS in $secondsRemaining seconds")
            }
            
            override fun onFinish() {
                // Countdown finished - dismiss the dialog
                countdownDialog?.dismiss()
                countdownDialog = null
                
                // Clear the timer reference
                countDownTimer = null
                
                // Fetch current location before sending SOS
                fetchCurrentLocation()
            }
        }
        
        // Start the countdown timer
        countDownTimer?.start()
    }
    
    /**
     * Fetch current location of the user
     * Required for sending location data with SOS alert
     * Checks permission first, then fetches last known location
     */
    private fun fetchCurrentLocation() {
        // Check if ACCESS_FINE_LOCATION permission is granted
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Permission already granted, fetch location
                getLastKnownLocation()
            }
            else -> {
                // Permission not granted, request it
                locationPermissionLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }
    
    /**
     * Get the last known location using FusedLocationProviderClient
     * On success, passes latitude and longitude to sendSOS()
     * On failure, shows a Toast error message
     */
    private fun getLastKnownLocation() {
        // Check permission again before accessing location
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(
                this,
                "Location permission is required",
                Toast.LENGTH_SHORT
            ).show()
            return
        }
        
        // Get last known location
        fusedLocationClient.lastLocation
            .addOnSuccessListener { location: Location? ->
                if (location != null) {
                    // Location retrieved successfully
                    val latitude = location.latitude
                    val longitude = location.longitude
                    
                    // Pass location to sendSOS()
                    sendSOS(latitude, longitude)
                } else {
                    // Last known location is null (location services may be disabled)
                    Toast.makeText(
                        this,
                        "Unable to get location. Please enable location services.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .addOnFailureListener { exception ->
                // Failed to get location
                Toast.makeText(
                    this,
                    "Failed to get location: ${exception.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
    }
    
    /**
     * Send SOS alert with location and emergency information
     * This will notify emergency contacts and/or authorities
     * 
     * @param latitude The latitude coordinate of the user's location
     * @param longitude The longitude coordinate of the user's location
     */
    private fun sendSOS(latitude: Double, longitude: Double) {
        // Store coordinates in case we need to retry after permission grant
        pendingLatitude = latitude
        pendingLongitude = longitude
        
        // Check if SEND_SMS permission is granted
        when {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.SEND_SMS
            ) == PackageManager.PERMISSION_GRANTED -> {
                // Permission granted, send SMS
                sendSMSMessages(latitude, longitude)
            }
            else -> {
                // Permission not granted, request it
                smsPermissionLauncher.launch(Manifest.permission.SEND_SMS)
            }
        }
    }
    
    /**
     * Send SMS messages to all emergency contacts with SOS alert and location
     * 
     * @param latitude The latitude coordinate of the user's location
     * @param longitude The longitude coordinate of the user's location
     */
    private fun sendSMSMessages(latitude: Double, longitude: Double) {
        // Format the SOS message with location
        val message = """🚨 EMERGENCY ALERT 🚨
I am in danger and need help.
My current location:
https://maps.google.com/?q=$latitude,$longitude
Sent via SafeCommute App"""
        
        // Get SmsManager instance
        val smsManager = SmsManager.getDefault()
        
        // Send SMS to each emergency contact
        var successCount = 0
        var failureCount = 0
        
        for (contactNumber in emergencyContacts) {
            try {
                // Send SMS message
                smsManager.sendTextMessage(
                    contactNumber,
                    null, // Use default SMS service center
                    message,
                    null, // No pending intent for sent
                    null  // No pending intent for delivery
                )
                successCount++
            } catch (e: Exception) {
                // Failed to send SMS to this contact
                failureCount++
                // Log error (in production, use proper logging)
                e.printStackTrace()
            }
        }
        
        // Clear pending coordinates after sending
        pendingLatitude = null
        pendingLongitude = null
        
        // Show success message
        if (successCount > 0) {
            Toast.makeText(
                this,
                "SOS sent successfully",
                Toast.LENGTH_LONG
            ).show()
            
            // Vibrate phone briefly
            vibratePhone()
        } else {
            // All SMS sending failed
            Toast.makeText(
                this,
                "Failed to send SOS alerts. Please check your emergency contacts.",
                Toast.LENGTH_LONG
            ).show()
        }
    }
    
    /**
     * Vibrate the phone briefly to provide haptic feedback
     */
    private fun vibratePhone() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ (API 31+)
            val vibratorManager = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vibratorManager.defaultVibrator
        } else {
            // Older Android versions
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        
        // Vibrate for 500 milliseconds
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            // Android 8.0+ (API 26+)
            vibrator.vibrate(
                VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            // Older Android versions
            @Suppress("DEPRECATION")
            vibrator.vibrate(500)
        }
    }
}
