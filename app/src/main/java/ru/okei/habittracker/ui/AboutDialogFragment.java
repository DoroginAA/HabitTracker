package ru.okei.habittracker.ui;

import android.app.Dialog;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import ru.okei.habittracker.R;

/** Служебное окно «О программе» с темой проекта и данными автора. */
public class AboutDialogFragment extends DialogFragment {
    @NonNull
    @Override
    public Dialog onCreateDialog(@Nullable Bundle savedInstanceState) {
        View view = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_about, null, false);
        return new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.about_title)
                .setView(view)
                .setPositiveButton(R.string.action_ok, null)
                .create();
    }
}
