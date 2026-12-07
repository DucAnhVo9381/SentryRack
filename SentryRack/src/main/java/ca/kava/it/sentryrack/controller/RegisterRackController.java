// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC

package ca.kava.it.sentryrack.controller;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.model.InputValidator;
import ca.kava.it.sentryrack.model.RackRegistration;
import ca.kava.it.sentryrack.model.RackRepository;
import ca.kava.it.sentryrack.model.UserData;

public class RegisterRackController {

    public enum Field { RACK_NAME, FLOOR, ROOM }

    public interface Callback {
        void onFieldError(Field field, int errorResId);
        void onNotLoggedIn();
        void onSuccess(String rackId, String roomId);
        void onError(String message);
        // Edit mode: the rack's current values, to fill the form
        void onRackLoaded(String rackName, String floorName, String roomName);
    }

    private static final String DEFAULT_LOCATION_NAME = "Default LocationData";
    private static final String DEFAULT_BUILDING_NAME = "Default BuildingData";
    private static final String ROLE_ADMIN = "admin";
    private static final Pattern DIGITS = Pattern.compile("\\d+");

    private final RackRepository repository = new RackRepository();
    private final AuthController authController = new AuthController();
    private final Callback callback;

    public RegisterRackController(Callback callback) {
        this.callback = callback;
    }

    public boolean register(String rackName, String floorName, String roomName) {
        String rack = InputValidator.normalizeSpaces(rackName);
        String floor = InputValidator.normalizeSpaces(floorName);
        String room = InputValidator.normalizeSpaces(roomName);
        if (!validate(rack, floor, room)) {
            return false;
        }

        UserData userData = authController.getCurrentUser();
        if (userData == null) {
            callback.onNotLoggedIn();
            return false;
        }

        RackRegistration request = new RackRegistration(userData.getUid(), ROLE_ADMIN,
                DEFAULT_LOCATION_NAME, DEFAULT_BUILDING_NAME,
                floor, parseFloorLevel(floor), room, rack);

        repository.registerRack(request, new RackRepository.Callback() {
            @Override
            public void onSuccess(String rackId, String roomId) {
                callback.onSuccess(rackId, roomId);
            }

            @Override
            public void onDuplicateRack() {
                callback.onFieldError(Field.RACK_NAME, R.string.register_rack_duplicate_error);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
        return true;
    }

    //--- EDIT RACK - @author Anvesh Rachakonda @date 2026-12-07 ---

    /** Edit mode: reads the rack's name, floor and room (answer in onRackLoaded). */
    public void load(String rackId) {
        repository.loadRackDetails(rackId, new RackRepository.RackDetailsCallback() {
            @Override
            public void onLoaded(String rackName, String floorName, String roomName) {
                callback.onRackLoaded(rackName, floorName, roomName);
            }

            @Override
            public void onError(String message) {
                callback.onError(message);
            }
        });
    }

    /** Edit mode: same checks as registering, then renames / moves the rack. */
    public boolean update(String rackId, String rackName, String floorName, String roomName) {
        String rack = InputValidator.normalizeSpaces(rackName);
        String floor = InputValidator.normalizeSpaces(floorName);
        String room = InputValidator.normalizeSpaces(roomName);
        if (!validate(rack, floor, room)) {
            return false;
        }
        UserData userData = authController.getCurrentUser();
        if (userData == null) {
            callback.onNotLoggedIn();
            return false;
        }
        repository.updateRack(rackId, rack, floor, parseFloorLevel(floor), room, userData.getUid(),
                new RackRepository.UpdateRackCallback() {
                    @Override
                    public void onSuccess() {
                        callback.onSuccess(rackId, null);
                    }

                    @Override
                    public void onDuplicateRack() {
                        callback.onFieldError(Field.RACK_NAME, R.string.register_rack_duplicate_error);
                    }

                    @Override
                    public void onError(String message) {
                        callback.onError(message);
                    }
                });
        return true;
    }

    // Checks every field so the user sees all the problems at once (register and edit)
    private boolean validate(String rack, String floor, String room) {
        boolean valid = true;
        valid &= checkField(Field.RACK_NAME, rack, InputValidator.isValidRackName(rack),
                R.string.register_rack_name_error, R.string.register_rack_name_invalid);
        valid &= checkField(Field.FLOOR, floor, InputValidator.isValidFloorName(floor),
                R.string.register_rack_floor_error, R.string.register_rack_floor_invalid);
        valid &= checkField(Field.ROOM, room, InputValidator.isValidRoomName(room),
                R.string.register_rack_room_error, R.string.register_rack_room_invalid);
        return valid;
    }

    // Sends the right error text to the screen. Returns true when the field is valid.
    private boolean checkField(Field field, String value, boolean isValid,
                               int emptyErrorResId, int invalidErrorResId) {
        if (InputValidator.isBlank(value)) {
            callback.onFieldError(field, emptyErrorResId);
            return false;
        }
        if (!isValid) {
            callback.onFieldError(field, invalidErrorResId);
            return false;
        }
        return true;
    }

    private Integer parseFloorLevel(String floorName) {
        Matcher matcher = DIGITS.matcher(floorName);
        if (!matcher.find()) return null;
        try {
            return Integer.valueOf(matcher.group());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}