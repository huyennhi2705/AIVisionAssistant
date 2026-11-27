package com.example.aivisionassistant.view.activity;

import android.content.Context;
import com.example.aivisionassistant.view.DisplayPrefs;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;

import com.example.aivisionassistant.R;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Activity chính chứa NavHost + BottomNavigationView + Toolbar.
 * Không chứa nghiệp vụ.
 *
 * "Nhận diện" và "Tìm kiếm" cùng trỏ tới cameraFragment (khác nhau ở tham số
 * recognizeOnly), nên điều hướng được xử lý thủ công thay cho NavigationUI.
 */
public class MainActivity extends AppCompatActivity {

    private static final String ARG_RECOGNIZE_ONLY = "recognizeOnly";

    private NavController navController;
    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;
    private View navDivider;
    private boolean syncingSelection = false;
    private boolean bottomInsetOnRoot = false;

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(DisplayPrefs.wrap(newBase));
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        DisplayPrefs.applyTheme(this);
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);

        View root = findViewById(R.id.mainRoot);
        toolbar = findViewById(R.id.toolbar);
        bottomNav = findViewById(R.id.bottomNav);
        navDivider = findViewById(R.id.navDivider);
        setSupportActionBar(toolbar);

        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), root);
        controller.setAppearanceLightStatusBars(false);
        controller.setAppearanceLightNavigationBars(false);
        applyWindowInsets(root);

        NavHostFragment host = (NavHostFragment)
                getSupportFragmentManager().findFragmentById(R.id.navHostFragment);
        if (host == null) return;
        navController = host.getNavController();

        bottomNav.setOnItemSelectedListener(item -> {
            if (syncingSelection) return true;
            return navigateTo(item.getItemId());
        });
        bottomNav.setOnItemReselectedListener(item -> navigateTo(item.getItemId()));

        navController.addOnDestinationChangedListener((controller1, destination, args) -> {
            int id = destination.getId();
            boolean isDetail = id == R.id.objectDetailFragment;
            int visibility = isDetail ? View.GONE : View.VISIBLE;
            bottomNav.setVisibility(visibility);
            navDivider.setVisibility(visibility);
            toolbar.setTitle(destination.getLabel());
            // Nút quay lại cho các màn hình con
            if (isDetail || id == R.id.helpFragment) {
                toolbar.setNavigationIcon(R.drawable.ic_back);
                toolbar.setNavigationContentDescription(R.string.cd_back_button);
                toolbar.setNavigationOnClickListener(v -> navController.popBackStack());
            } else {
                toolbar.setNavigationIcon(null);
            }
            // Khi ẩn menu dưới, chừa chỗ cho thanh điều hướng hệ thống
            bottomInsetOnRoot = isDetail;
            ViewCompat.requestApplyInsets(findViewById(R.id.mainRoot));
            syncSelection(id, args);
        });
    }

    /** Chừa chỗ cho status bar, vùng khuyết và thanh điều hướng hệ thống. */
    private void applyWindowInsets(View root) {
        final int navHeight = getResources().getDimensionPixelSize(R.dimen.bottom_nav_height);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets bars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bottomInsetOnRoot ? bars.bottom : 0);
            bottomNav.setPadding(0, 0, 0, bars.bottom);
            ViewGroup.LayoutParams lp = bottomNav.getLayoutParams();
            lp.height = navHeight + bars.bottom;
            bottomNav.setLayoutParams(lp);
            return insets;
        });
    }

    /** Đồng bộ mục được tô vàng với màn hình hiện tại (kể cả khi bấm Back). */
    private void syncSelection(int destinationId, Bundle args) {
        int itemId = 0;
        if (destinationId == R.id.homeFragment) {
            itemId = R.id.nav_home;
        } else if (destinationId == R.id.cameraFragment) {
            boolean recognizeOnly = args != null && args.getBoolean(ARG_RECOGNIZE_ONLY, false);
            itemId = recognizeOnly ? R.id.nav_camera : R.id.nav_search;
        } else if (destinationId == R.id.historyFragment) {
            itemId = R.id.nav_history;
        } else if (destinationId == R.id.settingsFragment) {
            itemId = R.id.nav_settings;
        }
        if (itemId != 0 && bottomNav.getSelectedItemId() != itemId) {
            syncingSelection = true;
            bottomNav.setSelectedItemId(itemId);
            syncingSelection = false;
        }
    }

    private boolean navigateTo(int itemId) {
        if (navController == null) return false;
        int current = navController.getCurrentDestination() == null
                ? 0 : navController.getCurrentDestination().getId();

        if (itemId == R.id.nav_home) {
            if (current != R.id.homeFragment
                    && !navController.popBackStack(R.id.homeFragment, false)) {
                navController.navigate(R.id.homeFragment);
            }
            return true;
        }

        NavOptions options = new NavOptions.Builder()
                .setPopUpTo(R.id.homeFragment, false)
                .build();

        if (itemId == R.id.nav_camera || itemId == R.id.nav_search) {
            boolean recognizeOnly = itemId == R.id.nav_camera;
            if (current == R.id.cameraFragment) {
                Bundle currentArgs = navController.getCurrentBackStackEntry() == null
                        ? null : navController.getCurrentBackStackEntry().getArguments();
                boolean currentRecognize = currentArgs != null
                        && currentArgs.getBoolean(ARG_RECOGNIZE_ONLY, false);
                if (currentRecognize == recognizeOnly) return true;
            }
            Bundle b = new Bundle();
            b.putBoolean(ARG_RECOGNIZE_ONLY, recognizeOnly);
            navController.navigate(R.id.cameraFragment, b, options);
            return true;
        }
        if (itemId == R.id.nav_history) {
            if (current != R.id.historyFragment) {
                navController.navigate(R.id.historyFragment, null, options);
            }
            return true;
        }
        if (itemId == R.id.nav_settings) {
            if (current != R.id.settingsFragment) {
                navController.navigate(R.id.settingsFragment, null, options);
            }
            return true;
        }
        return false;
    }

    public NavController getNavController() { return navController; }
}