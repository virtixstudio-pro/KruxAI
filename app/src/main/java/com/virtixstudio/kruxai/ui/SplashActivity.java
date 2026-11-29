package com.virtixstudio.kruxai.ui;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

import com.google.firebase.auth.FirebaseAuth;

/**
 * Point d'entrée sans écran : aiguille tout de suite vers l'accueil ou la connexion.
 * (L'ancien splash animé a été supprimé.)
 */
public class SplashActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        boolean signedIn = FirebaseAuth.getInstance().getCurrentUser() != null;
        startActivity(new Intent(this, signedIn ? MainActivity.class : AuthWelcomeActivity.class));
        finish();
        overridePendingTransition(0, 0);
    }
}
