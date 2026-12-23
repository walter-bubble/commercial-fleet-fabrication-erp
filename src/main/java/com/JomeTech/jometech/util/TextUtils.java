package com.JomeTech.jometech.util;

public final class TextUtils {
    private TextUtils() {}

    public static String truncate(String s, int max) {
        if (s == null) return null;
        String t = s.trim();
        return t.length() <= max ? t : t.substring(0, max - 1) + "…";
    }
}
