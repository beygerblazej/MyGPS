package com.example.mygps;

import android.Manifest;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int PERMISSIONS_REQUEST_CODE = 123;

    private MapView map;
    private LocationManager locationManager;
    private TextView latitudeText, longitudeText, providerText;
    private TextView statusGpsText, statusInternetText;
    private Marker myMarker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Context ctx = getApplicationContext();
        Configuration.getInstance().load(
                ctx,
                androidx.preference.PreferenceManager.getDefaultSharedPreferences(ctx)
        );

        setContentView(R.layout.activity_main);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        latitudeText = findViewById(R.id.Latitude);
        longitudeText = findViewById(R.id.Longitude);
        providerText = findViewById(R.id.Provider);
        statusGpsText = findViewById(R.id.status_gps);
        statusInternetText = findViewById(R.id.status_internet);

        map = findViewById(R.id.mapview);
        map.setTileSource(TileSourceFactory.MAPNIK);
        map.setMultiTouchControls(true);
        map.getController().setZoom(15.0);

        myMarker = new Marker(map);
        myMarker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        myMarker.setIcon(getResources().getDrawable(R.drawable.marker_red));
        map.getOverlays().add(myMarker);

        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        checkAndRequestPermissions();
        updateStatus();
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {

        double lat = location.getLatitude();
        double lon = location.getLongitude();

        latitudeText.setText("Latitude: " + lat);
        longitudeText.setText("Longitude: " + lon);
        providerText.setText("Provider: GPS");

        GeoPoint point = new GeoPoint(lat, lon);
        map.getController().animateTo(point);
        myMarker.setPosition(point);
        map.invalidate();

        updateStatus();
    }

    private void updateStatus() {
        ConnectivityManager cm =
                (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkInfo net = cm.getActiveNetworkInfo();

        if (net != null && net.isConnected()) {
            statusInternetText.setText("Internet: ON");
            statusInternetText.setTextColor(Color.GREEN);
        } else {
            statusInternetText.setText("Internet: OFF");
            statusInternetText.setTextColor(Color.RED);
        }

        boolean gps = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        statusGpsText.setText(gps ? "GPS: ON" : "GPS: OFF");
        statusGpsText.setTextColor(gps ? Color.GREEN : Color.RED);
    }

    private void startLocationUpdates() {
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) return;

        locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER,
                2000,
                5,
                this
        );
    }

    private void checkAndRequestPermissions() {
        String[] permissions = {
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
        };

        List<String> needed = new ArrayList<>();
        for (String p : permissions)
            if (ContextCompat.checkSelfPermission(this, p)
                    != PackageManager.PERMISSION_GRANTED)
                needed.add(p);

        if (!needed.isEmpty())
            ActivityCompat.requestPermissions(
                    this,
                    needed.toArray(new String[0]),
                    PERMISSIONS_REQUEST_CODE
            );
        else
            startLocationUpdates();
    }

    @Override
    public void onPause() {
        super.onPause();
        map.onPause();
        locationManager.removeUpdates(this);
    }

    @Override
    public void onResume() {
        super.onResume();
        map.onResume();
        startLocationUpdates();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        new MenuInflater(this).inflate(R.menu.main_menu, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {

        if (item.getItemId() == R.id.action_share) {
            shareCoordinates();
            return true;
        }

        if (item.getItemId() == R.id.action_save) {
            saveMapSnapshot();
            return true;
        }

        return super.onOptionsItemSelected(item);
    }

    private void shareCoordinates() {
        if (myMarker.getPosition() == null) return;

        GeoPoint p = myMarker.getPosition();
        String txt = p.getLatitude() + " " + p.getLongitude();

        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_TEXT, txt);
        startActivity(Intent.createChooser(i, "Udostępnij"));
    }

    private void saveMapSnapshot() {
        map.setDrawingCacheEnabled(true);
        Bitmap bmp = Bitmap.createBitmap(map.getDrawingCache());
        map.setDrawingCacheEnabled(false);

        ContentValues cv = new ContentValues();
        cv.put(MediaStore.Images.Media.DISPLAY_NAME, "map.png");
        cv.put(MediaStore.Images.Media.MIME_TYPE, "image/png");

        Uri uri = getContentResolver().insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv);

        try (OutputStream os = getContentResolver().openOutputStream(uri)) {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, os);
            Toast.makeText(this, "Mapa zapisana", Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Log.e("SAVE", "Błąd zapisu", e);
        }
    }
}
