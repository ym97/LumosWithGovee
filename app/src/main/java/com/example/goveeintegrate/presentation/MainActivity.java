package com.example.goveeintegrate.presentation;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.util.Log;

import com.example.goveeintegrate.R;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.MediaType;
import org.json.JSONObject;

import java.io.IOException;

public class MainActivity extends Activity {

    private SensorManager sensorManager;
    private Sensor gyroscope;
    private float cumulativeRotation = 0.0f;  // To accumulate the Z-axis rotation
    private final float rotationThreshold = 5.0f; // Adjusted threshold for waving detection
    private boolean isDeviceOn = false; // Track the device state

    private MediaPlayer mediaPlayer; // For sound playback

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Initialize the sensor manager and gyroscope
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        gyroscope = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE);

        // Initialize MediaPlayer with the sound
        mediaPlayer = MediaPlayer.create(this, R.raw.lumos); // Add "lumos.mp3" to res/raw

        // Register the sensor listener
        if (gyroscope != null) {
            sensorManager.registerListener(gyroListener, gyroscope, SensorManager.SENSOR_DELAY_UI);
        }
    }

    private final SensorEventListener gyroListener = new SensorEventListener() {
        private long lastToggleTime = 0; // To track the last toggle time
        private final long debounceTime = 10000; // 1-second debounce time

        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event != null) {
                // Z-axis rotation value
                float zRotation = event.values[2];

                // Accumulate the Z-axis rotation value over time
                cumulativeRotation += zRotation;

                // Log the cumulative rotation for debugging
                //Log.d("GyroListener", "Cumulative Rotation: " + cumulativeRotation);

                // Current time in milliseconds
                long currentTime = System.currentTimeMillis();

                // Check for threshold detection
                if (Math.abs(cumulativeRotation) >= rotationThreshold) {
                    if ((currentTime - lastToggleTime) >= debounceTime) {
                        if (!isDeviceOn && cumulativeRotation > 0) {
                            // Waving motion detected for ON
                            //Log.d("GyroListener", "Turning device ON");
                            controlGoveeDevice(1); // Turn device ON
                            playSound();
                            isDeviceOn = true;
                        } else if (isDeviceOn && cumulativeRotation < 0) {
                            // Waving motion detected for OFF
                            //Log.d("GyroListener", "Turning device OFF");
                            controlGoveeDevice(0); // Turn device OFF
                            isDeviceOn = false;
                        }
                        lastToggleTime = currentTime; // Update the last toggle time
                    }
                    cumulativeRotation = 0.0f; // Reset after detecting
                }
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
            // Not required for this logic, but can be used to handle sensor accuracy changes
        }
    };

    private void playSound() {
        if (mediaPlayer == null) {
            mediaPlayer = MediaPlayer.create(this, R.raw.lumos);
        }

        mediaPlayer.setOnCompletionListener(mp -> {
            // Release MediaPlayer resources after playback completes
            mediaPlayer.release();
            mediaPlayer = null;
        });

        mediaPlayer.start();
    }

    private void controlGoveeDevice(int value) {
        OkHttpClient client = new OkHttpClient();

        JSONObject json = new JSONObject();
        JSONObject payload = new JSONObject();
        JSONObject capability = new JSONObject();

        try {
            json.put("requestId", "123e4567-e89b-12d3-a456-426614174000"); // Use a unique ID
            payload.put("sku", "H6072"); // Replace with your device's SKU
            payload.put("device", "99:D7:CF:37:31:31:2B:23"); // Replace with your device ID
            capability.put("type", "devices.capabilities.on_off");
            capability.put("instance", "powerSwitch");
            capability.put("value", value); // 1 for ON, 0 for OFF
            payload.put("capability", capability);
            json.put("payload", payload);
        } catch (Exception e) {
            e.printStackTrace();
        }

        String body = json.toString();
        RequestBody requestBody = RequestBody.create(MediaType.parse("application/json; charset=utf-8"), body);

        Request request = new Request.Builder()
                .url("https://openapi.api.govee.com/router/api/v1/device/control")
                .addHeader("Content-Type", "application/json")
                .addHeader("Govee-API-Key", "80bd09e3-655a-468c-9419-35cb0b3ecf3d") // Replace with your Govee API key
                .post(requestBody)
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                e.printStackTrace();
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    System.out.println("Govee device controlled successfully!");
                } else {
                    System.out.println("Failed to control device: " + response.code());
                }
            }
        });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        // Unregister the sensor listener to conserve resources
        if (sensorManager != null) {
            sensorManager.unregisterListener(gyroListener);
        }

        // Release the MediaPlayer resource
        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }
    }
}
