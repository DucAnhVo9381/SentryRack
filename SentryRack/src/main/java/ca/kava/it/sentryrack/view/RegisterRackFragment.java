// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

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

    // Edit mode (opened from Rack details): same form, prefilled - Anvesh Rachakonda 2026-12-07
    private static final String ARG_EDIT_RACK_ID = "editRackId";
    private String editRackId;
    private String loadedRack;
    private String loadedFloor;
    private String loadedRoom;

    /** Opens this screen to edit an existing rack's name, floor and room. */
    public static RegisterRackFragment newEditInstance(String rackId) {
        RegisterRackFragment fragment = new RegisterRackFragment();
        Bundle args = new Bundle();
        args.putString(ARG_EDIT_RACK_ID, rackId);
        fragment.setArguments(args);
        return fragment;
    }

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

        // Shared helper (also used by Login/Sign up): clears the error on focus or typing
        // - Anvesh Rachakonda 2026-12-07
        Utility.clearErrorOnInput(rackNameInput, rackNameLayout);
        Utility.clearErrorOnInput(floorInput, floorLayout);
        Utility.clearErrorOnInput(roomInput, roomLayout);

        editRackId = getArguments() != null ? getArguments().getString(ARG_EDIT_RACK_ID) : null;
        if (editRackId != null) {
            setUpEditMode(view);
        }
        return view;
    }

    // Edit texts, no image or ID info card, and fill the form with the rack's current values
    private void setUpEditMode(View view) {
        ((TextView) view.findViewById(R.id.registerRackTitle)).setText(R.string.edit_rack_title);
        ((TextView) view.findViewById(R.id.registerRackSubtitle)).setText(R.string.edit_rack_subtitle);
        view.findViewById(R.id.registerRackImageContainer).setVisibility(View.GONE);
        view.findViewById(R.id.registerRackInfoCard).setVisibility(View.GONE);
        registerButton.setText(R.string.edit_rack_save);
        registerButton.setEnabled(false);   // until the current values are loaded
        controller.load(editRackId);
    }

    @Override
    public void onRackLoaded(String rackName, String floorName, String roomName) {
        if (!isAdded()) return;
        loadedRack = rackName;
        loadedFloor = floorName;
        loadedRoom = roomName;
        rackNameInput.setText(rackName);
        floorInput.setText(floorName);
        roomInput.setText(roomName);
        registerButton.setEnabled(true);
    }

    private void registerRack() {
        rackNameLayout.setError(null);
        floorLayout.setError(null);
        roomLayout.setError(null);

        registeredRackName = InputValidator.normalizeSpaces(Utility.getText(rackNameInput));
        String floor = InputValidator.normalizeSpaces(Utility.getText(floorInput));
        String room = InputValidator.normalizeSpaces(Utility.getText(roomInput));
        boolean started;
        if (editRackId == null) {
            started = controller.register(registeredRackName, floor, room);
        } else if (registeredRackName.equals(loadedRack) && floor.equals(loadedFloor)
                && room.equals(loadedRoom)) {
            // Nothing changed: just go back to the details
            requireActivity().getSupportFragmentManager().popBackStack();
            return;
        } else {
            started = controller.update(editRackId, registeredRackName, floor, room);
        }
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
        if (editRackId != null) {
            // Edited: the details screen updates live from Firebase
            Utility.showLongToast(requireContext(),
                    getString(R.string.edit_rack_saved, registeredRackName));
            requireActivity().getSupportFragmentManager().popBackStack();
            return;
        }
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
}