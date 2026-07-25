package com.example.pulsegram;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class MainActivity extends AppCompatActivity {

    private EditText etUsername, etMessage;
    private Button btnSetUsername, btnSend;
    private ListView lvMessages;

    private String username = "Guest";
    private ArrayList<String> messagesList;
    private ArrayAdapter<String> messagesAdapter;

    private OkHttpClient client;
    private Handler handler;
    private Runnable pollRunnable;

    private static final String SERVER_URL = "http://127.0.0.1:5000";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        client = new OkHttpClient();
        handler = new Handler();

        etUsername = findViewById(R.id.etUsername);
        etMessage = findViewById(R.id.etMessage);
        btnSetUsername = findViewById(R.id.btnSetUsername);
        btnSend = findViewById(R.id.btnSend);
        lvMessages = findViewById(R.id.lvMessages);

        // Загружаем сохранённое имя
        username = getSharedPreferences("pulsegram", MODE_PRIVATE)
                .getString("username", "Guest");
        etUsername.setText(username);

        messagesList = new ArrayList<>();
        messagesAdapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                messagesList
        );
        lvMessages.setAdapter(messagesAdapter);

        // Кнопка установки ника
        btnSetUsername.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String name = etUsername.getText().toString().trim();
                if (!name.isEmpty()) {
                    username = name;
                    getSharedPreferences("pulsegram", MODE_PRIVATE)
                            .edit()
                            .putString("username", username)
                            .apply();
                    Toast.makeText(MainActivity.this,
                            "Имя установлено: " + username,
                            Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(MainActivity.this,
                            "Введите имя",
                            Toast.LENGTH_SHORT).show();
                }
            }
        });

        // Кнопка отправки сообщения
        btnSend.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                sendMessage();
            }
        });

        // Запускаем автообновление сообщений (каждые 2 секунды)
        startPolling();
    }

    private void startPolling() {
        pollRunnable = new Runnable() {
            @Override
            public void run() {
                fetchMessages();
                handler.postDelayed(this, 2000);
            }
        };
        handler.post(pollRunnable);
    }

    private void fetchMessages() {
        Request request = new Request.Builder()
                .url(SERVER_URL + "/messages")
                .get()
                .build();

        client.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(Call call, IOException e) {
                // Сервер недоступен — просто игнорируем
            }

            @Override
            public void onResponse(Call call, Response response) throws IOException {
                if (response.isSuccessful()) {
                    try {
                        String body = response.body().string();
                        JSONArray jsonMessages = new JSONArray(body);

                        final ArrayList<String> newMessages = new ArrayList<>();
                        for (int i = 0; i < jsonMessages.length(); i++) {
                            JSONObject msg = jsonMessages.getJSONObject(i);
                            String user = msg.getString("username");
                            String text = msg.getString("text");
                            newMessages.add(user + ": " + text);
                        }

                        runOnUiThread(() -> {
                            messagesList.clear();
                            messagesList.addAll(newMessages);
                            messagesAdapter.notifyDataSetChanged();
                            if (!messagesList.isEmpty()) {
                                lvMessages.setSelection(messagesList.size() - 1);
                            }
                        });

                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                }
            }
        });
    }

    private void sendMessage() {
        String text = etMessage.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }

        try {
            JSONObject json = new JSONObject();
            json.put("username", username);
            json.put("text", text);

            RequestBody body = RequestBody.create(
                    json.toString(),
                    MediaType.parse("application/json; charset=utf-8")
            );

            Request request = new Request.Builder()
                    .url(SERVER_URL + "/send")
                    .post(body)
                    .build();

            client.newCall(request).enqueue(new Callback() {
                @Override
                public void onFailure(Call call, IOException e) {
                    runOnUiThread(() ->
                            Toast.makeText(MainActivity.this,
                                    "Ошибка отправки: " + e.getMessage(),
                                    Toast.LENGTH_SHORT).show());
                }

                @Override
                public void onResponse(Call call, Response response) {
                    runOnUiThread(() -> {
                        if (response.isSuccessful()) {
                            etMessage.setText("");
                        } else {
                            Toast.makeText(MainActivity.this,
                                    "Ошибка сервера: " + response.code(),
                                    Toast.LENGTH_SHORT).show();
                        }
                    });
                }
            });

        } catch (Exception e) {
            Toast.makeText(this, "Ошибка: " + e.getMessage(), Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (handler != null && pollRunnable != null) {
            handler.removeCallbacks(pollRunnable);
        }
    }
}