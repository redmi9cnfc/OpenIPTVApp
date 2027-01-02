package com.kraftplay.openiptv.lsposed;

import android.content.Context;
import android.content.pm.PackageManager;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Properties;

import de.robv.android.xposed.XposedBridge;


final class RailProfile {
    private static final String DIRECTORY = "aa-layout/v1";

    final ProjectionRegions regions;
    private final Properties names;
    final String rail, spacer, map, horizontalPanel, rightHandPanel, verticalPanel;

    RailProfile(ClassLoader loader, Properties names) throws ReflectiveOperationException {
        this.names = names;
        rail = name("rail", "rail");
        spacer = name("railSpacer", "rail_spacer");
        map = name("mapView", "map");
        horizontalPanel = name("horizontalPanel", "gh_coolwalk_facet_bar");
        rightHandPanel = name("rightHandPanel", "gh_coolwalk_facet_bar_rhd");
        verticalPanel = name("verticalPanel", "gh_coolwalk_vertical_facet_bar");
        regions = new ProjectionRegions(
                loader.loadClass(name("layout")),
                loader.loadClass(name("window")),
                this
        );
    }

    String name(String key) {
        return name(key, null);
    }

    String name(String key, String fallback) {
        String value = names.getProperty(key, fallback);
        if (value == null || value.isEmpty()) {
            throw new IllegalArgumentException("Missing layout profile entry: " + key);
        }
        return value;
    }

    static RailProfile forHost(Context host, int version) {
        PackageManager pm = host.getPackageManager();
        String source = LSPosedHook.TARGET_APP;
        String exact = version + ".properties";

        RailProfile exactProfile = read(host, pm, source, exact);
        if (exactProfile != null) return exactProfile;

        try {
            String[] files = pm.getResourcesForApplication(source).getAssets().list(DIRECTORY);
            if (files != null) {
                Arrays.sort(files, Collections.reverseOrder());
                for (String file : files) {
                    if (file.equals(exact) || !file.matches("[0-9]+\\.properties")) continue;
                    RailProfile profile = read(host, pm, source, file);
                    if (profile != null) return profile;
                }
            }
        } catch (PackageManager.NameNotFoundException | IOException ignored) {}

        XposedBridge.log("OpenIPTV Rail: No compatible layout profile found for AA versionCode=" + version);
        return null;
    }

    private static RailProfile read(Context host, PackageManager pm, String source, String file) {
        String path = DIRECTORY + "/" + file;
        try (InputStream input = pm.getResourcesForApplication(source).getAssets().open(path)) {
            Properties names = new Properties();
            names.load(new InputStreamReader(input, StandardCharsets.UTF_8));
            RailProfile profile = new RailProfile(host.getClassLoader(), names);
            XposedBridge.log("OpenIPTV Rail: Loaded layout profile " + file + " from " + source);
            return profile;
        } catch (FileNotFoundException | PackageManager.NameNotFoundException missing) {
            return null;
        } catch (IOException | ReflectiveOperationException | RuntimeException | LinkageError err) {
            XposedBridge.log("OpenIPTV Rail: Cannot use profile " + file + ": " + err.getMessage());
            return null;
        }
    }
}
