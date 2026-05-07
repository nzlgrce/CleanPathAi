package com.example.cleanpathai;

import androidx.fragment.app.FragmentActivity;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import android.Manifest;
import android.content.pm.PackageManager;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import android.location.Location;


public class MapSelectionActivity extends FragmentActivity implements OnMapReadyCallback {

    private GoogleMap mMap;
    private Button btnConfirmLocation;
    private Button btnCurrentLocation;
    private FusedLocationProviderClient fusedLocationClient;
    private static final int LOCATION_PERMISSION_REQUEST = 1001;

    private Button btnMapTypeNormal, btnMapTypeSatellite, btnMapTypeTerrain;
    private Marker selectedMarker;
    private double selectedLatitude = 9.735619;
    private double selectedLongitude = 123.812421;
    private static final String FIXED_LOCATION = "Tagbilaran City, Bohol";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map_selection);

        // Initialize views
        initViews();
        
        // Initialize map
        initMap();
    }

    private void initViews() {
        btnConfirmLocation = findViewById(R.id.btnConfirmLocation);
        btnMapTypeNormal = findViewById(R.id.btnMapTypeNormal);
        btnMapTypeSatellite = findViewById(R.id.btnMapTypeSatellite);
        btnMapTypeTerrain = findViewById(R.id.btnMapTypeTerrain);
        btnCurrentLocation = findViewById(R.id.btnCurrentLocation);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        btnCurrentLocation.setOnClickListener(v -> getCurrentLocation());


        btnConfirmLocation.setOnClickListener(v -> confirmLocation());
    }

    private void initMap() {
        // Obtain the SupportMapFragment and get notified when the map is ready to be used.
        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.mapSelection);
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

        // Default coordinates for Tagbilaran City, Bohol
        LatLng defaultLocation = new LatLng(9.735619, 123.812421); // Tagbilaran City, Bohol
        
        // Add a marker at the default location and move the camera
        mMap.addMarker(new MarkerOptions()
                .position(defaultLocation)
                .title("Default Location")
                .snippet("Tagbilaran City, Bohol"));
        
        // Move camera to the location with appropriate zoom level
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(defaultLocation, 15.0f));
        
        // Enable map interactions
        mMap.getUiSettings().setAllGesturesEnabled(true);
        mMap.getUiSettings().setZoomControlsEnabled(true);
        mMap.getUiSettings().setZoomGesturesEnabled(true);
        mMap.getUiSettings().setScrollGesturesEnabled(true);
        mMap.getUiSettings().setRotateGesturesEnabled(true);
        mMap.getUiSettings().setTiltGesturesEnabled(true);
        
        // Set up map type toggle buttons
        setUpMapTypeToggle();
        
        // Set up click listener for placing markers
        mMap.setOnMapClickListener(this::onMapClick);
    }
    
    /**
     * Handle map click events to place a marker
     */
    private void onMapClick(LatLng latLng) {
        // Clear any existing markers
        if (selectedMarker != null) {
            selectedMarker.remove();
        }
        
        // Add the new marker at the clicked location
        selectedMarker = mMap.addMarker(new MarkerOptions()
                .position(latLng)
                .title("Selected Location")
                .snippet("Tap Confirm to select this location"));
        
        // Store the selected location coordinates
        selectedLatitude = latLng.latitude;
        selectedLongitude = latLng.longitude;
        
        // Show a toast message to confirm selection
        Toast.makeText(this, "Location selected! Tap Confirm to proceed.", Toast.LENGTH_SHORT).show();
    }
    
    /**
     * Set up map type toggle buttons
     */
    private void setUpMapTypeToggle() {
        if (btnMapTypeNormal != null) {
            btnMapTypeNormal.setOnClickListener(v -> {
                if (mMap != null) {
                    mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
                    highlightSelectedMapType(btnMapTypeNormal);
                }
            });
        }
        
        if (btnMapTypeSatellite != null) {
            btnMapTypeSatellite.setOnClickListener(v -> {
                if (mMap != null) {
                    mMap.setMapType(GoogleMap.MAP_TYPE_SATELLITE);
                    highlightSelectedMapType(btnMapTypeSatellite);
                }
            });
        }
        
        if (btnMapTypeTerrain != null) {
            btnMapTypeTerrain.setOnClickListener(v -> {
                if (mMap != null) {
                    mMap.setMapType(GoogleMap.MAP_TYPE_TERRAIN);
                    highlightSelectedMapType(btnMapTypeTerrain);
                }
            });
        }
        
        // Set normal map type as default
        if (mMap != null) {
            mMap.setMapType(GoogleMap.MAP_TYPE_NORMAL);
        }
        
        // Highlight the default selected button
        if (btnMapTypeNormal != null) {
            highlightSelectedMapType(btnMapTypeNormal);
        }
    }
    
    /**
     * Highlight the selected map type button
     */
    private void highlightSelectedMapType(Button selectedButton) {
        // Reset all buttons
        if (btnMapTypeNormal != null) {
            btnMapTypeNormal.setBackgroundColor(getResources().getColor(android.R.color.transparent));
        }
        if (btnMapTypeSatellite != null) {
            btnMapTypeSatellite.setBackgroundColor(getResources().getColor(android.R.color.transparent));
        }
        if (btnMapTypeTerrain != null) {
            btnMapTypeTerrain.setBackgroundColor(getResources().getColor(android.R.color.transparent));
        }
        
        // Highlight selected button
        if (selectedButton != null) {
            selectedButton.setBackgroundColor(getResources().getColor(android.R.color.holo_blue_light));
        }
    }
    /**
     * Get user's current location
     */
    private void getCurrentLocation() {

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {

            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    LOCATION_PERMISSION_REQUEST);
            return;
        }

        fusedLocationClient.getLastLocation()
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        updateMapToLocation(location);
                    } else {
                        Toast.makeText(this, "Unable to get current location.", Toast.LENGTH_SHORT).show();
                    }
                });
    }

    private void updateMapToLocation(Location location) {

        LatLng currentLatLng = new LatLng(location.getLatitude(), location.getLongitude());

        if (selectedMarker != null) {
            selectedMarker.remove();
        }

        selectedMarker = mMap.addMarker(new MarkerOptions()
                .position(currentLatLng)
                .title("My Current Location"));

        mMap.animateCamera(CameraUpdateFactory.newLatLngZoom(currentLatLng, 17f));

        selectedLatitude = location.getLatitude();
        selectedLongitude = location.getLongitude();

        Toast.makeText(this, "Using your current location.", Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                getCurrentLocation();
            } else {
                Toast.makeText(this, "Location permission denied.", Toast.LENGTH_SHORT).show();
            }
        }
    }

    /**
     * Confirm the selected location and return to ReportWasteActivity
     */
    private void confirmLocation() {
        if (selectedMarker == null) {
            Toast.makeText(this, "Please select a location first.", Toast.LENGTH_SHORT).show();
            return;
        }

        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Confirm Location")
                .setMessage("Are you sure you want to submit this location?")
                .setPositiveButton("Yes", (dialog, which) -> {
                    // Send the selected coordinates back
                    Intent resultIntent = new Intent();
                    resultIntent.putExtra("latitude", selectedLatitude);
                    resultIntent.putExtra("longitude", selectedLongitude);
                    setResult(RESULT_OK, resultIntent);
                    finish();
                })
                .setNegativeButton("No", (dialog, which) -> dialog.dismiss())
                .show();
    }
}