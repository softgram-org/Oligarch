package org.telegram.messenger;

import java.util.regex.Pattern;

public final class OligarchBrand {

    private static final Pattern LATIN = Pattern.compile("(?<![@/.#=A-Za-z0-9_-])Telegram(?![A-Za-z0-9])");

    private OligarchBrand() {
    }

    public static String rename(String value) {
        if (value == null || value.length() < 8) {
            return value;
        }
        if (value.indexOf("Telegram") >= 0) {
            value = LATIN.matcher(value).replaceAll("Oligarch");
        }
        if (value.indexOf("\u062A\u0644\u06AF\u0631\u0627\u0645") >= 0) {
            value = value.replace("\u062A\u0644\u06AF\u0631\u0627\u0645", "\u0627\u0648\u0644\u06CC\u06AF\u0627\u0631\u0634");
        }
        return value;
    }
}
