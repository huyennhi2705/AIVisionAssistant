package com.example.aivisionassistant.view.navigation;

import androidx.annotation.IdRes;
import androidx.fragment.app.Fragment;
import androidx.navigation.NavController;
import androidx.navigation.fragment.NavHostFragment;

import com.example.aivisionassistant.R;

/**
 * Lớp tiện ích điều hướng — gom toàn bộ lời gọi navigate về một chỗ.
 */
public class NavigationManager {

    private final NavController navController;

    public NavigationManager(Fragment hostFragment) {
        this.navController = NavHostFragment.findNavController(hostFragment);
    }

    public NavigationManager(NavController navController) {
        this.navController = navController;
    }

    public void goHome()            { navigate(R.id.homeFragment); }
    public void goCamera()          { navigate(R.id.cameraFragment); }
    public void goHistory()         { navigate(R.id.historyFragment); }
    public void goSettings()        { navigate(R.id.settingsFragment); }
    public void goHelp()            { navigate(R.id.helpFragment); }
    public void goObjectDetail()    { navigate(R.id.objectDetailFragment); }
    public void goObjectDetail(long historyId) {
        android.os.Bundle b = new android.os.Bundle();
        b.putLong("historyId", historyId);
        navController.navigate(R.id.objectDetailFragment, b);
    }

    public void popBack() {
        if (navController.getPreviousBackStackEntry() != null) {
            navController.popBackStack();
        }
    }

    public boolean popIfNotStart() {
        return navController.popBackStack();
    }

    private void navigate(@IdRes int destinationId) {
        navController.navigate(destinationId);
    }

    public NavController getNavController() { return navController; }
}