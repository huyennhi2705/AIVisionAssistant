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

public class HelpFragment extends Fragment {

    private TTSManager tts;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup c,
                             @Nullable Bundle s) {
        return inflater.inflate(R.layout.fragment_help, c, false);
    }

    @Override
    public void onViewCreated(@NonNull View v, @Nullable Bundle s) {
        super.onViewCreated(v, s);
        tts = TTSManager.getInstance(requireContext());
        tts.speak(getString(R.string.help_intro) + " " + getString(R.string.help_step_1_body), true);
    }
}