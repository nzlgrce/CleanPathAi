package com.example.cleanpathai;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import androidx.fragment.app.FragmentActivity;
import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import java.util.List;
import java.util.ArrayList;

public class MapActivity extends FragmentActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private FirebaseFirestore db;
    private static final String TAG = "MapActivity";
    private static final String EXTRA_LATITUDE = "latitude";
    private static final String EXTRA_LONGITUDE = "longitude";
    private static final String EXTRA_TITLE = "title";
    private static final String EXTRA_SNIPPET = "snippet";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);
        
        // Initialize Firestore
        db = FirebaseFirestore.getInstance();

        // Obtain the SupportMapFragment and get notified when the map is ready to be used.
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }
    }

    /**
     * Manipulates the map once available.
     * This callback is triggered when the map is ready to be used.
     * This is where we can add markers or lines, add listeners or move the camera.
     */
    @Override
    public void onMapReady(GoogleMap googleMap) {
        mMap = googleMap;

        // Check if we have specific coordinates to show
        Intent intent = getIntent();
        if (intent.hasExtra(EXTRA_LATITUDE) && intent.hasExtra(EXTRA_LONGITUDE)) {
            // Show specific location
            double latitude = intent.getDoubleExtra(EXTRA_LATITUDE, 9.735619);
            double longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, 123.812421);
            String title = intent.getStringExtra(EXTRA_TITLE);
            String snippet = intent.getStringExtra(EXTRA_SNIPPET);
            
            LatLng specificLocation = new LatLng(latitude, longitude);
            
            // Add marker for specific location
            mMap.addMarker(new MarkerOptions()
                    .position(specificLocation)
                    .title(title != null ? title : "Waste Location")
                    .snippet(snippet != null ? snippet : "Specific waste location"));
            
            // Move camera to the specific location
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(specificLocation, 16.0f));
                    
            // Enable map interactions
            mMap.getUiSettings().setAllGesturesEnabled(true);
            mMap.getUiSettings().setZoomControlsEnabled(true);
            mMap.getUiSettings().setZoomGesturesEnabled(true);
            mMap.getUiSettings().setScrollGesturesEnabled(true);
            mMap.getUiSettings().setRotateGesturesEnabled(true);
            mMap.getUiSettings().setTiltGesturesEnabled(true);
                    
            // Set normal map type as default
            mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
        } else {
            // Show all reports
            // Default coordinates for Tagbilaran City, Bohol
            LatLng guiwanon = new LatLng(9.735619, 123.812421); // Tagbilaran City, Bohol
            
            // Add a marker at the default location and move the camera
            mMap.addMarker(new MarkerOptions()
                    .position(guiwanon)
                    .title("Default Location")
                    .snippet("Tagbilaran City, Bohol"));
            
            // Move camera to the location with appropriate zoom level
            mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(guiwanon, 15.0f));
            
            // Enable map interactions
            mMap.getUiSettings().setAllGesturesEnabled(true);
            mMap.getUiSettings().setZoomControlsEnabled(true);
            mMap.getUiSettings().setZoomGesturesEnabled(true);
            mMap.getUiSettings().setScrollGesturesEnabled(true);
            mMap.getUiSettings().setRotateGesturesEnabled(true);
            mMap.getUiSettings().setTiltGesturesEnabled(true);
            
            // Set normal map type as default
            mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
            
            // Load waste reports and add markers
            loadWasteReports();
        }
    }
    
    /**
     * Load waste reports from Firestore and add markers to the map
     */
    private void loadWasteReports() {
        db.collection("reports")
                .get()
                .addOnCompleteListener(task -> {
                    if (task.isSuccessful()) {
                        for (QueryDocumentSnapshot document : task.getResult()) {
                            // Get report data
                            String category = document.getString("category");
                            String location = document.getString("location");
                            Double latitude = document.getDouble("latitude");
                            Double longitude = document.getDouble("longitude");
                            
                            // Use stored coordinates if available, otherwise use default
                            if (latitude != null && longitude != null) {
                                LatLng wasteLocation = new LatLng(latitude, longitude);
                                mMap.addMarker(new MarkerOptions()
                                        .position(wasteLocation)
                                        .title(category != null ? category : "Waste Report")
                                        .snippet(location != null ? location : "Location not specified"));
                            } else {
                                // Fallback to default location if coordinates aren't available
                                LatLng defaultLocation = new LatLng(9.735619, 123.812421);
                                mMap.addMarker(new MarkerOptions()
                                        .position(defaultLocation)
                                        .title(category != null ? category : "Waste Report")
                                        .snippet(location != null ? location : "Tagbilaran City, Bohol"));
                            }
                        }
                    } else {
                        Log.w(TAG, "Error getting documents.", task.getException());
                        // Add sample markers as fallback
                        addSampleMarkers();
                    }
                });
    }
    
    /**
     * Add sample markers for demonstration purposes
     */
    private void addSampleMarkers() {
        // These are sample locations - in a real app, these would come from Firestore
        // Adjusted to be closer to Tagbilaran City, Bohol
        LatLng[] sampleLocations = {
            new LatLng(9.7360, 123.8130),
            new LatLng(9.7350, 123.8120),
            new LatLng(9.7370, 123.8110),
            new LatLng(9.7340, 123.8140)
        };
        
        String[] wasteTypes = {
            "Plastic Waste",
            "Organic Waste",
            "Metal Waste",
            "Mixed Waste"
        };
        
        for (int i = 0; i < sampleLocations.length; i++) {
            mMap.addMarker(new MarkerOptions()
                    .position(sampleLocations[i])
                    .title(wasteTypes[i])
                    .snippet("Tagbilaran City, Bohol"));
        }
    }
}