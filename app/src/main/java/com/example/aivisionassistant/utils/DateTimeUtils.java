package com.example.aivisionassistant.utils;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DateTimeUtils {
    public static String formatTimestamp(long ts) {
        return new SimpleDateFormat("HH:mm dd/MM/yyyy", Locale.getDefault())
                .format(new Date(ts));
    }
    public static String formatTimestampHm(long ts) {
        return new SimpleDateFormat("HH 'giờ' mm 'phút'", Locale.getDefault())
                .format(new Date(ts));
    }
}