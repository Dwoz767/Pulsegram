package com.example.pulsegram; // <-- поменяй, если у тебя другой package

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;

public class MessageAdapter extends ArrayAdapter<String> {

    private LayoutInflater inflater;

    public MessageAdapter(@NonNull Context context, @NonNull List<String> objects) {
        super(context, 0, objects);
        inflater = LayoutInflater.from(context);
    }

    @NonNull
    @Override
    public View getView(int position, @Nullable View convertView,
                        @NonNull ViewGroup parent) {

        if (convertView == null) {
            convertView = inflater.inflate(R.layout.item_message, parent, false);
        }

        String msg = getItem(position);

        TextView tvMessageText = convertView.findViewById(R.id.tvMessageText);
        tvMessageText.setText(msg != null ? msg : "");

        return convertView;
    }
}