package com.michael.battleshipgame;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;

import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.app.AppCompatActivity;

import com.michael.battleshipgame.game.GameActivity;
import com.michael.battleshipgame.multiplayer.LobbyActivity;

/** Entry screen for starting a local match or opening the online lobby. */
public class MainActivity extends AppCompatActivity {

    private Button startGameButton;

    /** Applies the app theme and wires the two game-mode entry points. */
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);

        startGameButton = findViewById(R.id.startGameButton);
        Button multiplayerButton = findViewById(R.id.multiplayerButton);
        Button accountButton = findViewById(R.id.accountButton);

        startGameButton.setOnClickListener(v -> {
            Intent intent = new Intent(
                    MainActivity.this,
                    GameActivity.class
            );

            startActivity(intent);
        });

        multiplayerButton.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, LobbyActivity.class)));
        accountButton.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AccountActivity.class)));
    }
}