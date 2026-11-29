package com.example.aivisionassistant.view.navigation;

import android.os.Bundle;
import androidx.navigation.NavController;
import com.example.aivisionassistant.R;

public class NavigationManager {

    private final NavController navController;

    public NavigationManager(NavController navController) {
        this.navController = navController;
    }

    // Hàm lấy NavController (dùng cho HomeFragment)
    public NavController getNavController() {
        return navController;
    }

    // Điều hướng về Trang chủ
    public void goHome() {
        if (navController.getCurrentDestination() != null &&
                navController.getCurrentDestination().getId() != R.id.homeFragment) {
            navController.navigate(R.id.homeFragment);
        }
    }

    // Điều hướng sang Camera
    public void goCamera() {
        navController.navigate(R.id.cameraFragment);
    }

    // Điều hướng sang Lịch sử
    public void goHistory() {
        navController.navigate(R.id.historyFragment);
    }

    // Điều hướng sang Cài đặt
    public void goSettings() {
        navController.navigate(R.id.settingsFragment);
    }

    // Điều hướng sang Trợ giúp
    public void goHelp() {
        navController.navigate(R.id.helpFragment);
    }

    // ĐÂY LÀ HÀM ĐANG BỊ THIẾU GÂY LỖI TRONG HISTORYFRAGMENT
    public void goObjectDetail(long objectId) {
        Bundle args = new Bundle();
        args.putLong("objectId", objectId);
        navController.navigate(R.id.objectDetailFragment, args);
    }
}