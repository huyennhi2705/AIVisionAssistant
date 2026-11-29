package com.example.aivisionassistant.view.fragment;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.aivisionassistant.R;
import com.example.aivisionassistant.controller.accessibility.TTSManager;
import com.example.aivisionassistant.view.navigation.NavigationManager;

public class HomeFragment extends Fragment {

    private NavigationManager nav;
    private TTSManager tts;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c,
                             @Nullable Bundle s) {
        return inflater.inflate(R.layout.fragment_home, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        nav = new NavigationManager(androidx.navigation.Navigation.findNavController(v));
        tts = TTSManager.getInstance(requireContext());

        tts.speak(getString(R.string.home_greeting_tts), true);

        v.findViewById(R.id.btnFindObject).setOnClickListener(x -> {
            tts.speak(getString(R.string.home_button_find_object), true);
            nav.goCamera();
        });
        v.findViewById(R.id.btnRecognize).setOnClickListener(x -> {
            tts.speak(getString(R.string.home_button_recognize), true);
            Bundle b = new Bundle();
            b.putBoolean("recognizeOnly", true);
            // Trong HomeFragment.java
            nav = new NavigationManager(androidx.navigation.Navigation.findNavController(v));
        });
        v.findViewById(R.id.btnHistory).setOnClickListener(x -> {
            tts.speak(getString(R.string.home_button_history), true);
            nav.goHistory();
        });
        v.findViewById(R.id.btnSettings).setOnClickListener(x -> {
            tts.speak(getString(R.string.home_button_settings), true);
            nav.goSettings();
        });
        v.findViewById(R.id.btnHelp).setOnClickListener(x -> {
            tts.speak(getString(R.string.home_button_help), true);
            nav.goHelp();
        });
    }
}