package com.example.womensafetyapp;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.telephony.SmsManager;
import android.util.Log;
import android.widget.Toast;
import android.widget.VideoView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.switchmaterial.SwitchMaterial;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity implements SensorEventListener {

    private static final String TAG = "MainActivity";
    private static final String PREFS_NAME = "WomenSafetyPrefs";
    private static final String SOS_CONTACTS_KEY = "TrustedContacts";
    private static final String EMERGENCY_CALL_CONTACTS_KEY = "EmergencyCallContacts";
    private static final String SHAKE_SOS_ENABLED_KEY = "ShakeSOSEnabled";

    private static final int PERMISSIONS_REQUEST_CODE = 100;
    private static final int CALL_PERMISSION_REQUEST_CODE = 101;
    private FusedLocationProviderClient fusedLocationClient;
    private VideoView backgroundVideoView;

    // For handling sequential emergency calls
    private ArrayList<String> emergencyCallQueue;
    private int nextCallIndex = -1;

    // For shake detection
    private SensorManager sensorManager;
    private Sensor accelerometer;
    private float acceleration;
    private float currentAcceleration;
    private float lastAcceleration;
    private static final int SHAKE_THRESHOLD = 15; // Adjusted for sensitivity

    private boolean shakeToSOSEnabled = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Load shake preference
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        shakeToSOSEnabled = prefs.getBoolean(SHAKE_SOS_ENABLED_KEY, false);

        // Setup background video
        backgroundVideoView = findViewById(R.id.background_video);
        Uri uri = Uri.parse("https://www.shutterstock.com/shutterstock/videos/3586942057/preview/stock-footage-teen-girl-play-in-red-cape-against-sun-sky-brave-superhero-woman-meets-day-dawn-superhero-girl.webm");
        backgroundVideoView.setVideoURI(uri);
        backgroundVideoView.setOnPreparedListener(mp -> {
            mp.setLooping(true);
            mp.setVolume(0, 0); // Mute the video
            backgroundVideoView.start(); // Start playing once prepared
        });

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        // Initialize sensor manager for shake detection
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sensorManager != null) {
            accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        }
        acceleration = 0f;
        currentAcceleration = SensorManager.GRAVITY_EARTH;
        lastAcceleration = SensorManager.GRAVITY_EARTH;

        MaterialButton sosButton = findViewById(R.id.sos_button);
        sosButton.setOnClickListener(v -> checkAndRequestPermissions());

        MaterialButton callAllEmergencyButton = findViewById(R.id.call_all_emergency_button);
        callAllEmergencyButton.setOnClickListener(v -> checkAndRequestCallPermission(true));

        MaterialButton chooseContactCallButton = findViewById(R.id.choose_contact_call_button);
        chooseContactCallButton.setOnClickListener(v -> checkAndRequestCallPermission(false));

        MaterialButton addEmergencyContactButton = findViewById(R.id.add_emergency_contact_button);
        addEmergencyContactButton.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, EmergencyContactsActivity.class);
            startActivity(intent);
        });

        MaterialButton manageContactsButton = findViewById(R.id.manage_contacts_button);
        manageContactsButton.setOnClickListener(v -> {
            Intent intent = new Intent(MainActivity.this, ContactsActivity.class);
            startActivity(intent);
        });

        SwitchMaterial shakeToggleButton = findViewById(R.id.shake_toggle_button);
        shakeToggleButton.setChecked(shakeToSOSEnabled);
        shakeToggleButton.setOnCheckedChangeListener((buttonView, isChecked) -> {
            shakeToSOSEnabled = isChecked;
            prefs.edit().putBoolean(SHAKE_SOS_ENABLED_KEY, isChecked).apply();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (accelerometer != null) {
            sensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }
        // Resume video playback
        if (emergencyCallQueue != null && nextCallIndex != -1) {
            // User has returned from the dialer. Let's process the next call.
            nextCallIndex++;
            callNextContactInSequence();
        } else if (!backgroundVideoView.isPlaying()) {
             backgroundVideoView.start();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        sensorManager.unregisterListener(this);
        // Pause video playback
        backgroundVideoView.pause();
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (!shakeToSOSEnabled) {
            return;
        }

        if (event.sensor.getType() == Sensor.TYPE_ACCELEROMETER) {
            float[] values = event.values;
            float x = values[0];
            float y = values[1];
            float z = values[2];

            lastAcceleration = currentAcceleration;
            currentAcceleration = (float) Math.sqrt((double) (x * x + y * y + z * z));
            float delta = currentAcceleration - lastAcceleration;
            acceleration = acceleration * 0.9f + delta;

            if (acceleration > SHAKE_THRESHOLD) {
                // Shake detected, trigger SOS action
                sosAction();
            }
        }
    }

    @Override
    public void onAccuracyChanged(Sensor sensor, int accuracy) {
        // Can be ignored for this application
    }

    private void checkAndRequestPermissions() {
        String[] permissions = {
                Manifest.permission.SEND_SMS,
                Manifest.permission.ACCESS_FINE_LOCATION
        };

        List<String> listPermissionsNeeded = new ArrayList<>();
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                listPermissionsNeeded.add(permission);
            }
        }

        if (!listPermissionsNeeded.isEmpty()) {
            ActivityCompat.requestPermissions(this, listPermissionsNeeded.toArray(new String[0]), PERMISSIONS_REQUEST_CODE);
        } else {
            // Permissions are already granted, proceed with SOS action
            sosAction();
        }
    }

    private void checkAndRequestCallPermission(boolean callAll) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.CALL_PHONE}, CALL_PERMISSION_REQUEST_CODE);
        } else {
            // Permission is already granted, proceed with the call
            if (callAll) {
                startEmergencyCallSequence();
            } else {
                chooseContactToCall();
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSIONS_REQUEST_CODE) {
            boolean allSmsAndLocationPermissionsGranted = true;
            for (int grantResult : grantResults) {
                if (grantResult != PackageManager.PERMISSION_GRANTED) {
                    allSmsAndLocationPermissionsGranted = false;
                    break;
                }
            }

            if (allSmsAndLocationPermissionsGranted) {
                // All permissions granted, proceed with SOS action
                sosAction();
            } else {
                Toast.makeText(this, "SMS and Location permissions are required for the SOS feature.", Toast.LENGTH_SHORT).show();
            }
        } else if (requestCode == CALL_PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Call permission granted, but we need to know which action to trigger
                // The user will have to click the button again.
            } else {
                Toast.makeText(this, "Call permission is required to make an emergency call.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    private void sosAction() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        String message = "I am in danger! My current location is: http://maps.google.com/maps?q=" + location.getLatitude() + "," + location.getLongitude();
                        sendSmsToContacts(message);
                    } else {
                        Toast.makeText(MainActivity.this, "Could not get location. SOS not sent.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void sendSmsToContacts(String message) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> contacts = prefs.getStringSet(SOS_CONTACTS_KEY, new HashSet<>());

        if (contacts.isEmpty()) {
            Toast.makeText(this, "No trusted contacts found. Please add some.", Toast.LENGTH_SHORT).show();
            return;
        }

        SmsManager smsManager = SmsManager.getDefault();
        for (String contact : contacts) {
            try {
                String phoneNumber = contact.split(" - ")[1];
                smsManager.sendTextMessage(phoneNumber, null, message, null, null);
            } catch (Exception e) {
                Log.e(TAG, "Failed to send SOS to contact: " + contact, e);
            }
        }
        Toast.makeText(this, "SOS messages sent to all trusted contacts!", Toast.LENGTH_SHORT).show();
    }

    private void startEmergencyCallSequence() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> contactsSet = prefs.getStringSet(EMERGENCY_CALL_CONTACTS_KEY, new HashSet<>());

        if (contactsSet.isEmpty()) {
            Toast.makeText(this, "No emergency call contacts found. Please add some.", Toast.LENGTH_SHORT).show();
            return;
        }

        emergencyCallQueue = new ArrayList<>(contactsSet);
        nextCallIndex = 0;
        callNextContactInSequence();
    }

    private void callNextContactInSequence() {
        if (emergencyCallQueue == null || nextCallIndex < 0 || nextCallIndex >= emergencyCallQueue.size()) {
            emergencyCallQueue = null;
            nextCallIndex = -1;
            Toast.makeText(this, "Finished emergency call sequence.", Toast.LENGTH_SHORT).show();
            return;
        }

        String contact = emergencyCallQueue.get(nextCallIndex);
        String name = contact.split(" - ")[0];
        String phone = contact.split(" - ")[1];

        new AlertDialog.Builder(this)
            .setTitle("Next Emergency Call")
            .setMessage("Ready to call " + name + "? (" + (nextCallIndex + 1) + " of " + emergencyCallQueue.size() + ")")
            .setPositiveButton("Call", (dialog, which) -> {
                Intent intent = new Intent(Intent.ACTION_CALL);
                intent.setData(Uri.parse("tel:" + phone));
                try {
                    startActivity(intent);
                } catch (SecurityException e) {
                    Log.e(TAG, "Failed to make emergency call to " + phone, e);
                    nextCallIndex++;
                    callNextContactInSequence();
                }
            })
            .setNegativeButton("Skip", (dialog, which) -> {
                nextCallIndex++;
                callNextContactInSequence();
            })
            .setNeutralButton("End Sequence", (dialog, which) -> {
                emergencyCallQueue = null;
                nextCallIndex = -1;
            })
            .setCancelable(false)
            .show();
    }


    private void chooseContactToCall() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        Set<String> contactsSet = prefs.getStringSet(EMERGENCY_CALL_CONTACTS_KEY, new HashSet<>());

        if (contactsSet.isEmpty()) {
            Toast.makeText(this, "No emergency call contacts found. Please add some.", Toast.LENGTH_SHORT).show();
            return;
        }

        final ArrayList<String> contacts = new ArrayList<>(contactsSet);
        String[] contactNames = new String[contacts.size()];
        for (int i = 0; i < contacts.size(); i++) {
            contactNames[i] = contacts.get(i).split(" - ")[0];
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Choose a contact to call");
        builder.setItems(contactNames, (dialog, which) -> {
            String selectedContact = contacts.get(which);
            String phoneNumber = selectedContact.split(" - ")[1];
            Intent intent = new Intent(Intent.ACTION_CALL);
            intent.setData(Uri.parse("tel:" + phoneNumber));
            try {
                startActivity(intent);
            } catch (SecurityException e) {
                Log.e(TAG, "Failed to make emergency call.", e);
            }
        });
        builder.show();
    }
}
