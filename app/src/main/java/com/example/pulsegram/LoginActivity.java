package com.example.pulsegram;

import androidx.appcompat.app.AppCompatActivity;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import org.json.JSONObject;

import java.io.IOException;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class LoginActivity extends AppCompatActivity {

    private EditText etUsername;
    private Button btnLogin;
    private ProgressBar progressBar;

    private OkHttpClient client;

    // Адрес нашего сервера
    private static final String SERVER_URL = "http://127.0.0.1:5000";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        client = new OkHttpClient();

        etUsername = findViewById(R.id.etPhone);   // используем поле для номера как поле для имени
        btnLogin = findViewById(R.id.btnSendCode); // кнопка отправки кода -> кнопка входа
        progressBar = findViewById(R.id.progressBar);

        // Скрываем поле для кода и кнопку верификации, так как они не нужны
        findViewById(R.id.etCode).setVisibility(View.GONE);
        findViewById(R.id.btnVerifyCode).setVisibility(View.GONE);

        btnLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String username = etUsername.getText().toString().trim();

                if (TextUtils.isEmpty(username)) {
                    Toast.makeText(LoginActivity.this,
                            "Введите имя пользователя", Toast.LENGTH_SHORT).show();
                    return;
                }

                loginToServer(username);
            }
        });
    }

    private void loginToServer(String username) {
        progressBar.setVisibility(View.VISIBLE);

        try {
            JSONObject json = new JSONObject();
            json.put("username", username);
            json.put("action", "login");

            RequestBody body = RequestBody.create(
                    json.toString(),
                    MediaType.parse("application/json; charset=utf-8")
            );

            Request request = new Request.Builder()
                    .url(SERVER_URL + "/login")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);
                        Toast.makeText(LoginActivity.this,
                                "Ошибка соединения с сервером: " + e.getMessage(),
                                Toast.LENGTH_LONG).show();
                    });
                }

                @Override
                public void onResponse(Call call, Response response) throws IOException {
                    runOnUiThread(() -> {
                        progressBar.setVisibility(View.GONE);

                        if (response.isSuccessful()) {
                            // Сохраняем имя пользователя
                            getSharedPreferences("pulsegram", MODE_PRIVATE)
                                    .edit()
                                    .putString("username", username)
                                    .apply();

                            Toast.makeText(LoginActivity.this,
                                    "Добро пожаловать, " + username + "!",
                                    Toast.LENGTH_SHORT).show();

                            goToMain();
                        } else {
                            Toast.makeText(LoginActivity.this,
                                    "Ошибка сервера: " + response.code(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });

        } catch (Exception e) {
            progressBar.setVisibility(View.GONE);
            Toast.makeText(this, "Ошибка: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    private void goToMain() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}