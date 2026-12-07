// Andres Zambrano N01495324 ONC
// Duc Anh Vo N01729381 0NC
// Anvesh Rachakonda N01661293 ONC
// Krushna Patel N01713093 ONC
package ca.kava.it.sentryrack.view;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.core.view.MenuCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.DialogFragment;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.navigation.NavigationView;
import com.google.android.material.snackbar.Snackbar;

import ca.kava.it.sentryrack.R;
import ca.kava.it.sentryrack.controller.AlertPushController;
import ca.kava.it.sentryrack.controller.AuthController;
import ca.kava.it.sentryrack.controller.RackFilterController;
import ca.kava.it.sentryrack.model.UserData;

import android.graphics.Bitmap;
import android.widget.ImageView;
import com.bumptech.glide.Glide;
import ca.kava.it.sentryrack.controller.ProfileController;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {
    // Bottom nav and drawer fields
    private DrawerLayout drawerLayout;
    private NavigationView navigationView;
    private BottomNavigationView bottomNav;
    private AlertBellBadge alertBell;
    private ActionBarDrawerToggle drawerToggle;   // menu icon, swapped for a back arrow on sub screens
    private ExtendedFloatingActionButton registerRackFab;

    // Search text + status filter shared with the Racks screen
    private RackFilterController filterController;

    // Runtime permission variables
    private FusedLocationProviderClient fusedLocationClient;
    private int locationPermissionDenied = 0;

    private static final String CHANNEL_ID = "location_channel";
    private static final int NOTIFICATION_ID = 1001;
    private static final String FULL_NAME = "Kava";

    private final ActivityResultLauncher<String[]> locationPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                boolean fineGranted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_FINE_LOCATION));
                boolean coarseGranted = Boolean.TRUE.equals(result.get(Manifest.permission.ACCESS_COARSE_LOCATION));

                if (fineGranted || coarseGranted) {
                    locationPermissionDenied = 0;
                    fetchDeviceLocation();
                } else {
                    locationPermissionDenied++;
                    if (locationPermissionDenied > 2) {
                        showSnackbar(getString(R.string.permission_denied_opening_settings), getString(R.string.drawer_settings), v -> {
                            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            intent.setData(Uri.fromParts("package", getPackageName(), null));
                            startActivity(intent);
                        });
                    } else {
                        showSnackbar(getString(R.string.location_permission_denied), getString(R.string.dismiss), null);
                    }
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SettingsFragment.applySavedTheme(this);
        SettingsFragment.applySavedOrientation(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.main_activity);

        filterController = new ViewModelProvider(this).get(RackFilterController.class);

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);
        createNotificationChannel();

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        alertBell = new AlertBellBadge(this, toolbar);   // alert count on the bell - Anvesh Rachakonda 2026-12-07

        drawerLayout = findViewById(R.id.drawerLayout);
        navigationView = findViewById(R.id.drawer_nav_view);

        View header = navigationView.getHeaderView(0);
        ImageButton closeButton = header.findViewById(R.id.btnCloseDrawer);
        closeButton.setOnClickListener(view -> drawerLayout.closeDrawer(GravityCompat.START));

        AuthController authController = new AuthController();
        UserData currentUserData = authController.getCurrentUser();
        if (currentUserData != null) {
            TextView txtUserName = header.findViewById(R.id.txtUserName);
            TextView txtUserEmail = header.findViewById(R.id.txtUserEmail);

            if (txtUserEmail != null && currentUserData.getEmail() != null) {
                txtUserEmail.setText(currentUserData.getEmail());
            }
            if (txtUserName != null && currentUserData.getDisplayName() != null) {
                txtUserName.setText(currentUserData.getDisplayName());
            }
        }
        refreshDrawerHeader();   // real name and photo
        navigationView.setNavigationItemSelectedListener(this);
        drawerToggle = new ActionBarDrawerToggle(this, drawerLayout, toolbar, R.string.open_drawer, R.string.close_drawer);
        drawerLayout.addDrawerListener(drawerToggle);
        drawerToggle.syncState();
        // Our own back arrow, so it does not depend on the theme
        drawerToggle.setHomeAsUpIndicator(ContextCompat.getDrawable(this, R.drawable.toolbar_back_arrow_ic));
        watchScreenForBackArrow();

        bottomNav = findViewById(R.id.bottomNavigation);

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();

            if (id == R.id.dashboard) {
                setCurrentFragment(new DashboardFragment());
                return true;
            } else if (id == R.id.racks) {
                setCurrentFragment(new RacksFragment());
                return true;
            } else if (id == R.id.activity) {
                setCurrentFragment(new ActivityFragment());
                return true;
            }
            return false;
        });

        if (savedInstanceState == null) {
            bottomNav.setSelectedItemId(R.id.dashboard);
            requestLocation();
            openAlertsFromNotification(getIntent());
        }

        // When user click on fab button, the previous screen will be added to a stack through fragment manager so back arrow works properly
        registerRackFab = findViewById(R.id.registerRackFab);
        registerRackFab.setOnClickListener(v ->
                getSupportFragmentManager()
                        .beginTransaction()
                        .replace(R.id.fragment_container, new RegisterRackFragment())
                        .addToBackStack(null)
                        .commit()
        );

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);

                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                }else if (current instanceof RegisterRackFragment || current instanceof RackDetailFragment) {
                    getSupportFragmentManager().popBackStack();
                } else if (!(getSupportFragmentManager().findFragmentById(R.id.fragment_container) instanceof DashboardFragment)) {
                    bottomNav.getMenu().findItem(R.id.dashboard).setChecked(true);
                    bottomNav.setSelectedItemId(R.id.dashboard);
                } else {
                    showCustomConfirmationDialog(null, null, v -> moveTaskToBack(true));
                }
            }
        });
    }

    // Drawer header: name, email and photo from the profile (Account screen).Photo: custom photo > Google photo > app logo. Called again when the profile changes.
    /** Drawer header: loads the profile once (app start) and shows it.
     * @author Anvesh Rachakonda
     * @date 2026-11-22
     */
    public void refreshDrawerHeader() {
        new ProfileController(new ProfileController.SimpleCallback() {
            @Override
            public void onProfileLoaded(String name, String email,
                                        Bitmap customPhoto, Uri googlePhoto,
                                        boolean isGoogle, boolean hasPassword) {
                showDrawerProfile(name, email, customPhoto, googlePhoto);
            }
        }).load();
    }

    /** Shows name, email and photo in the drawer header straight away
     * (the Account screen calls this the moment the user changes something).
     * Photo: custom > Google > app logo.
     */
    public void showDrawerProfile(String name, String email,
                                  Bitmap customPhoto, Uri googlePhoto) {
        if (isFinishing() || isDestroyed()) return;
        View header = navigationView.getHeaderView(0);
        TextView nameText = header.findViewById(R.id.txtUserName);
        TextView emailText = header.findViewById(R.id.txtUserEmail);
        ImageView photo = header.findViewById(R.id.profileImage);

        if (name != null && !name.isEmpty()) nameText.setText(name);
        if (email != null && !email.isEmpty()) emailText.setText(email);

        if (customPhoto != null) {
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            photo.setImageBitmap(customPhoto);
        } else if (googlePhoto != null) {
            photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
            Glide.with(this).load(googlePhoto).into(photo);
        } else {
            photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
            photo.setImageResource(R.drawable.homescreen_icon_background);
        }
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.toolbar_menu, menu);
        MenuCompat.setGroupDividerEnabled(menu, true);
        setUpSearch(menu);
        alertBell.attach();
        return true;
    }

    // Bell badge listens to the active alerts only while the app is on screen - Anvesh Rachakonda 2026-12-07
    @Override
    protected void onStart() {
        super.onStart();
        UserData user = new AuthController().getCurrentUser();
        alertBell.start(user == null ? null : user.getUid());
        AlertPushController.subscribe(user == null ? null : user.getUid());
    }

    // Tapping an alert notification opens the Alerts screen (app open or in the background)
    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openAlertsFromNotification(intent);
    }

    private void openAlertsFromNotification(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(AlertMessagingService.EXTRA_OPEN_ALERTS, false)) return;
        intent.removeExtra(AlertMessagingService.EXTRA_OPEN_ALERTS);   // only once, not after rotation
        setCurrentFragment(new AlertsFragment());
    }

    @Override
    protected void onStop() {
        alertBell.stop();
        super.onStop();
    }

    // Toolbar search: searches rack names. On any other screen it jumps to Racks first.
    private void setUpSearch(Menu menu) {
        MenuItem searchItem = menu.findItem(R.id.toolbar_search);
        SearchView searchView = (SearchView) searchItem.getActionView();
        if (searchView == null) return;

        searchView.setQueryHint(getString(R.string.racks_search_hint));
        searchView.setMaxWidth(Integer.MAX_VALUE);

        // After a screen rotation the search text is still kept by the filter controller: show it again
        String savedQuery = filterController.currentQuery();
        if (!savedQuery.isEmpty()) {
            searchItem.expandActionView();
            searchView.setQuery(savedQuery, false);
        }

        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                searchView.clearFocus();   // hide the keyboard, keep the results
                return true;
            }

            @Override
            public boolean onQueryTextChange(String newText) {
                filterController.setQuery(newText);
                showRacksForSearch(newText);
                return true;
            }
        });

        // Closing the search clears it
        searchItem.setOnActionExpandListener(new MenuItem.OnActionExpandListener() {
            @Override
            public boolean onMenuItemActionExpand(@NonNull MenuItem item) {
                return true;
            }

            @Override
            public boolean onMenuItemActionCollapse(@NonNull MenuItem item) {
                filterController.setQuery("");
                return true;
            }
        });
    }

    /** Alerts "View rack": opens Racks with that rack's name in the toolbar search.
     * The status chip is reset to All, so the rack is never hidden by a filter.
     * @author Anvesh Rachakonda
     * @date 2026-12-06
     */
    public void showRackInSearch(String rackName) {
        if (rackName == null || rackName.trim().isEmpty()) return;
        filterController.setStatusFilter(RackFilterController.StatusFilter.ALL);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        MenuItem searchItem = toolbar.getMenu().findItem(R.id.toolbar_search);
        SearchView searchView = searchItem == null ? null : (SearchView) searchItem.getActionView();
        if (searchView != null) {
            searchItem.expandActionView();
            searchView.setQuery(rackName, false);   // runs the search listener: filters and opens Racks
            searchView.clearFocus();                 // no keyboard
        } else {
            filterController.setQuery(rackName);
            bottomNav.setSelectedItemId(R.id.racks);
        }
    }

    // Typing in the search while on another screen opens the Racks screen
    private void showRacksForSearch(String text) {
        if (text == null || text.trim().isEmpty()) return;
        Fragment current = getSupportFragmentManager().findFragmentById(R.id.fragment_container);
        if (!(current instanceof RacksFragment)) {
            bottomNav.setSelectedItemId(R.id.racks);
        }
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.toolbar_alerts) {
            setCurrentFragment(new AlertsFragment());
            return true;
        } else if (id == R.id.action_help_center) {
            setCurrentFragment(new HelpCenterFragment());
            return true;
        } else if (id == R.id.action_contact) {
            showContactSupportSheet();
            return true;
        } else if (id == R.id.overflow_about) {
            setCurrentFragment(new AboutFragment());
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    @Override
    public boolean onNavigationItemSelected(@NonNull MenuItem menuItem) {
        int itemId = menuItem.getItemId();

        if (itemId == R.id.drawer_account) {
            setCurrentFragment(new AccountFragment());
        } else if (itemId == R.id.drawer_settings) {
            setCurrentFragment(new SettingsFragment());
        } else if (itemId == R.id.drawer_feedback) {
            setCurrentFragment(new FeedbackFragment()); // full FeedbackData screen (D4)
        } else if (itemId == R.id.drawer_logout) {
            confirmLogout();
        }
        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    private void setCurrentFragment(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    // Navigate from Dashboard to Racks through bottom navigation (keep setCurrentFragment private)
    public void selectBottomNavItem(int itemId) {
        bottomNav.setSelectedItemId(itemId);
    }

    // Register Rack and Rack detail show a back arrow instead of the drawer menu icon.
    // Listens to every screen change, even the ones started from inside a fragment.
    private void watchScreenForBackArrow() {
        getSupportFragmentManager().registerFragmentLifecycleCallbacks(
                new FragmentManager.FragmentLifecycleCallbacks() {
                    @Override
                    public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment fragment) {
                        if (fragment instanceof DialogFragment) return;   // dialogs do not change the screen
                        showBackArrow(fragment instanceof RegisterRackFragment
                                || fragment instanceof RackDetailFragment);

                        updateFabVisibility(fragment);
                        alertBell.setOnAlertsScreen(fragment instanceof AlertsFragment);
                    }
                }, false);
    }

    // true = back arrow (drawer locked), false = menu icon (drawer works).
    // The drawer toggle alone swaps the icon, the ActionBar is not touched.
    private void showBackArrow(boolean show) {
        drawerToggle.setDrawerIndicatorEnabled(!show);   // disabled = back arrow
        if (show) {
            drawerToggle.setToolbarNavigationClickListener(
                    v -> getOnBackPressedDispatcher().onBackPressed());   // same as the system back button
            drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_LOCKED_CLOSED);
        } else {
            drawerToggle.setToolbarNavigationClickListener(null);
            drawerLayout.setDrawerLockMode(DrawerLayout.LOCK_MODE_UNLOCKED);
        }
    }

    // Fab only appears on the main monitoring screens
    private void updateFabVisibility(Fragment fragment) {
        boolean show = fragment instanceof DashboardFragment
                        || fragment instanceof AlertsFragment
                        || fragment instanceof ActivityFragment;

        if(show) {
            registerRackFab.hide();
            registerRackFab.postDelayed(() -> registerRackFab.show(), 75);      // Replay the fab entrance animation when navigating between screens that support the fab (comply with android standard)
        } else {
            registerRackFab.hide();     // Material hide animation
        }
    }

    public void confirmLogout() {
        showCustomConfirmationDialog(
                getString(R.string.logout_dialog_title),
                getString(R.string.logout_dialog_msg),
                v -> logout()
        );
    }

    private void logout() {
        AlertPushController.unsubscribeAll();   // no alert pushes after logout - Anvesh Rachakonda 2026-12-07
        AuthController authController = new AuthController();
        authController.logout();

        Intent intent = new Intent(this, LoginActivity.class);
        intent.putExtra(LoginActivity.FROM_LOGOUT, true);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    public void goToLogin() {
        logout();
    }

    private void showContactSupportSheet() {
        BottomSheetDialog sheet = new BottomSheetDialog(this);
        View sheetView = getLayoutInflater().inflate(R.layout.overflow_sheet_contact_support, null);
        sheet.setContentView(sheetView);

        sheetView.findViewById(R.id.contactEmailRow).setOnClickListener(v -> {
            sheet.dismiss();
            openSupportEmail();
        });
        sheetView.findViewById(R.id.contactCallRow).setOnClickListener(v -> {
            sheet.dismiss();
            openSupportDialer();
        });
        sheetView.findViewById(R.id.contactWebRow).setOnClickListener(v -> {
            sheet.dismiss();
            openSupportWebsite();
        });

        sheet.show();
    }

    private void openSupportEmail() {
        Intent email = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"));
        email.putExtra(Intent.EXTRA_EMAIL, new String[]{getString(R.string.contact_email_address)});
        email.putExtra(Intent.EXTRA_SUBJECT,
                getString(R.string.app_name) + " - " + getString(R.string.contact_title));
        startExternalApp(email);
    }

    private void openSupportDialer() {
        Intent dial = new Intent(Intent.ACTION_DIAL,
                Uri.parse("tel:" + getString(R.string.contact_phone_number)));
        startExternalApp(dial);
    }

    private void openSupportWebsite() {
        Intent web = new Intent(Intent.ACTION_VIEW,
                Uri.parse(getString(R.string.contact_web_url)));
        startExternalApp(web);
    }

    private void startExternalApp(Intent intent) {
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException e) {
            Snackbar.make(findViewById(R.id.fragment_container), R.string.contact_no_app, Snackbar.LENGTH_SHORT)
                    .setAnchorView(bottomNav)
                    .show();
        }
    }

    private String getAppVersion() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }

    private boolean hasLocationPermission() {
        return ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private boolean hasNotificationPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
                || ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void requestLocation() {
        if (hasLocationPermission() && hasNotificationPermission()) {
            fetchDeviceLocation();
            return;
        }
        String[] permissions = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                ? new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
                Manifest.permission.POST_NOTIFICATIONS}
                : new String[]{
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION};
        locationPermissionLauncher.launch(permissions);
    }

    private void fetchDeviceLocation() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
                && ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        CancellationTokenSource cts = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.getToken())
                .addOnSuccessListener(this, location -> {
                    if (location != null) {
                        double latitude = location.getLatitude();
                        double longitude = location.getLongitude();
                        String locationText = getString(R.string.lat) + latitude + ", " + getString(R.string.lon) + longitude;

                        showSnackbar(locationText, getString(R.string.dismiss), null);
                        triggerNotification(latitude, longitude);
                    } else {
                        showSnackbar(getString(R.string.location_could_not_be_determined), getString(R.string.dismiss), null);
                    }
                })
                .addOnFailureListener(this, e ->
                        showSnackbar(getString(R.string.location_error) + e.getLocalizedMessage(), getString(R.string.dismiss), null));
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.location_channel),
                    NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription(getString(R.string.channel_for_location_notifications));
            channel.enableVibration(true);

            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            if (notificationManager != null) {
                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    private void triggerNotification(double lat, double lng) {
        if (!hasNotificationPermission()) {
            return;
        }

        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle(FULL_NAME + getString(R.string.location_determined))
                .setContentText(getString(R.string.lat) + lat + ", " + getString(R.string.lon) + lng)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setAutoCancel(true);

        NotificationManager notificationManager = getSystemService(NotificationManager.class);
        if (notificationManager != null) {
            notificationManager.notify(NOTIFICATION_ID, builder.build());
        }
    }

    private void showSnackbar(String message, String actionText, View.OnClickListener listener) {
        Snackbar snackbar = Snackbar.make(findViewById(R.id.fragment_container), message, Snackbar.LENGTH_INDEFINITE);
        snackbar.setAction(actionText, v -> {
            if (listener != null) {
                listener.onClick(v);
            }
            snackbar.dismiss();
        });
        snackbar.show();
    }

    private void showCustomConfirmationDialog(String title, String message, View.OnClickListener onYesClick) {
        View dialogView = getLayoutInflater().inflate(R.layout.confirm_dialog, null);

        TextView txtTitle = dialogView.findViewById(R.id.confirmDialogTitle);
        TextView txtMessage = dialogView.findViewById(R.id.confirmDialogMessage);

        if (txtTitle != null && title != null) {
            txtTitle.setText(title);
        }
        if (txtMessage != null && message != null) {
            txtMessage.setText(message);
        }

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setView(dialogView)
                .create();

        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        Button btnNo = dialogView.findViewById(R.id.confirmDialogBtnNo);
        Button btnYes = dialogView.findViewById(R.id.confirmDialogBtnYes);

        btnNo.setOnClickListener(v -> dialog.dismiss());

        btnYes.setOnClickListener(v -> {
            dialog.dismiss();
            if (onYesClick != null) {
                onYesClick.onClick(v);
            }
        });

        dialog.show();
    }
}