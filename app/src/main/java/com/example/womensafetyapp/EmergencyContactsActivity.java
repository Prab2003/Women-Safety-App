package com.example.womensafetyapp;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class EmergencyContactsActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "WomenSafetyPrefs";
    private static final String EMERGENCY_CALL_CONTACTS_KEY = "EmergencyCallContacts";

    private ArrayList<String> emergencyContacts;
    private ArrayAdapter<String> emergencyAdapter;
    private SharedPreferences prefs;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_emergency_contacts);

        prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);

        ListView emergencyContactsList = findViewById(R.id.emergency_contacts_list);
        FloatingActionButton addEmergencyContactFab = findViewById(R.id.add_emergency_contact_fab);

        loadContacts();

        emergencyAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, emergencyContacts);
        emergencyContactsList.setAdapter(emergencyAdapter);

        addEmergencyContactFab.setOnClickListener(v -> showAddContactDialog(null, -1));

        emergencyContactsList.setOnItemClickListener((parent, view, position, id) -> {
            String selectedContact = emergencyContacts.get(position);
            showEditDeleteDialog(selectedContact, position);
        });
    }

    private void showAddContactDialog(String currentContact, int position) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle(currentContact == null ? "Add New Emergency Contact" : "Edit Emergency Contact");

        Context context = this;
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);

        final EditText nameInput = new EditText(context);
        nameInput.setHint("Name");
        layout.addView(nameInput);

        final EditText phoneInput = new EditText(context);
        phoneInput.setHint("Phone Number");
        phoneInput.setInputType(InputType.TYPE_CLASS_PHONE);
        layout.addView(phoneInput);

        if (currentContact != null) {
            String[] parts = currentContact.split(" - ");
            nameInput.setText(parts[0]);
            phoneInput.setText(parts[1]);
        }

        builder.setView(layout);

        builder.setPositiveButton(currentContact == null ? "Add" : "Save", (dialog, which) -> {
            String name = nameInput.getText().toString();
            String phone = phoneInput.getText().toString();

            if (name.isEmpty() || phone.isEmpty()) {
                return;
            }

            String contact = name + " - " + phone;

            if (position != -1) {
                emergencyContacts.set(position, contact);
            } else {
                emergencyContacts.add(contact);
            }
            emergencyAdapter.notifyDataSetChanged();
            saveContacts();
        });
        builder.setNegativeButton("Cancel", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void showEditDeleteDialog(String contact, int position) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Choose an action");
        builder.setItems(new CharSequence[]{"Edit", "Delete"}, (dialog, which) -> {
            if (which == 0) {
                showAddContactDialog(contact, position);
            } else {
                emergencyContacts.remove(position);
                emergencyAdapter.notifyDataSetChanged();
                saveContacts();
            }
        });
        builder.show();
    }

    private void saveContacts() {
        SharedPreferences.Editor editor = prefs.edit();
        Set<String> emergencySet = new HashSet<>(emergencyContacts);
        editor.putStringSet(EMERGENCY_CALL_CONTACTS_KEY, emergencySet);
        editor.apply();
    }

    private void loadContacts() {
        Set<String> emergencySet = prefs.getStringSet(EMERGENCY_CALL_CONTACTS_KEY, new HashSet<>());
        emergencyContacts = new ArrayList<>(emergencySet);
    }
}
