// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.RegisterRackController;
import ca.kava.it.sentryrack.model.InputValidator;

public class RegisterRackFragment extends Fragment implements RegisterRackController.Callback {

    private TextInputLayout rackNameLayout;
    private TextInputLayout floorLayout;
    private TextInputLayout roomLayout;
    private TextInputEditText rackNameInput;
    private TextInputEditText floorInput;
    private TextInputEditText roomInput;
    private MaterialButton registerButton;
    private RegisterRackController controller;
    private String registeredRackName = "";

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container,
                             Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.register_rack_fragment, container, false);

        rackNameLayout = view.findViewById(R.id.registerRackNameLayout);
        floorLayout = view.findViewById(R.id.registerRackFloorLayout);
        roomLayout = view.findViewById(R.id.registerRackRoomLayout);
        rackNameInput = view.findViewById(R.id.registerRackNameInput);
        floorInput = view.findViewById(R.id.registerRackFloorInput);
        roomInput = view.findViewById(R.id.registerRackRoomInput);
        registerButton = view.findViewById(R.id.registerRackButton);

        controller = new RegisterRackController(this);
        registerButton.setOnClickListener(v -> registerRack());

        // An error disappears as soon as the user edits that field
        rackNameInput.addTextChangedListener(new ClearErrorWatcher(rackNameLayout));
        floorInput.addTextChangedListener(new ClearErrorWatcher(floorLayout));
        roomInput.addTextChangedListener(new ClearErrorWatcher(roomLayout));

        return view;
    }

    private void registerRack() {
        rackNameLayout.setError(null);
        floorLayout.setError(null);
        roomLayout.setError(null);

        registeredRackName = InputValidator.normalizeSpaces(textOf(rackNameInput));
        boolean started = controller.register(registeredRackName, textOf(floorInput), textOf(roomInput));
        registerButton.setEnabled(!started);
    }

    @Override
    public void onFieldError(RegisterRackController.Field field, int errorResId) {
        if (!isAdded()) return;
        registerButton.setEnabled(true);
        String error = getString(errorResId);
        switch (field) {
            case RACK_NAME:
                rackNameLayout.setError(error);
                break;
            case FLOOR:
                floorLayout.setError(error);
                break;
            case ROOM:
                roomLayout.setError(error);
                break;
        }
    }

    @Override
    public void onNotLoggedIn() {
        if (!isAdded()) return;
        registerButton.setEnabled(true);
        Utility.showLongToast(requireContext(), getString(R.string.register_rack_login_required));
    }

    @Override
    public void onSuccess(String rackId, String roomId) {
        if (!isAdded()) return;
        registerButton.setEnabled(true);
        // Success: copy the new Rack ID (the sensor application needs it), tell the user,
        // and go back to the screen the FAB was pressed on - Anvesh Rachakonda 2026-12-07
        copyToClipboard(rackId);
        Utility.showLongToast(requireContext(),
                getString(R.string.register_rack_registered, registeredRackName));
        requireActivity().getSupportFragmentManager().popBackStack();
    }

    @Override
    public void onError(String message) {
        if (!isAdded()) return;
        registerButton.setEnabled(true);
        Utility.showLongToast(requireContext(), getString(R.string.register_rack_failed, message));
    }

    private void copyToClipboard(String rackId) {
        ClipboardManager clipboard =
                (ClipboardManager) requireContext().getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.register_rack_clip_label), rackId));
    }

    private String textOf(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString();
    }

    // Clears the error of one field when its text changes
    private static class ClearErrorWatcher implements TextWatcher {
        private final TextInputLayout layout;

        ClearErrorWatcher(TextInputLayout layout) {
            this.layout = layout;
        }

        @Override
        public void beforeTextChanged(CharSequence s, int start, int count, int after) {
        }

        @Override
        public void onTextChanged(CharSequence s, int start, int before, int count) {
            layout.setError(null);
        }

        @Override
        public void afterTextChanged(Editable s) {
        }
    }
}