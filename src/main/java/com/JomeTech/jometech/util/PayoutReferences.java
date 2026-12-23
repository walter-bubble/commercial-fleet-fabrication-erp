package com.JomeTech.jometech.util;


import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PayoutReferences {
    private static final Pattern ATTEMPT = Pattern.compile("^(.+)-A\\d+$");
    private PayoutReferences() {}

    /** "JOM-REQ-20261220-0001-A2" -> "JOM-REQ-20261220-0001", or null if not an attempt reference */
    public static String baseOf(String ref) {
        if (ref == null) return null;
        Matcher m = ATTEMPT.matcher(ref);
        return m.matches() ? m.group(1) : null;
    }
}
