package com.kira.kdownloader.settings.ui;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.kira.kdownloader.BuildConfig;
import com.kira.kdownloader.R;
import com.kira.kdownloader.settings.*;
import com.kira.kdownloader.settings.platform.SystemStatus;
import com.kira.kdownloader.settings.ui.components.*;
import com.kira.kdownloader.util.AppExecutors;
import com.kira.kdownloader.util.Formats;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.function.Function;

public final class SettingsFragment extends Fragment {
    private enum Route { HOME, DOWNLOADS, APPEARANCE, NETWORK, ADVANCED_ABOUT }

    private static final int MAX_IMPORT_BYTES = 256 * 1024;

    private SettingsViewModel vm;
    private Context appContext;
    private MaterialToolbar toolbar;
    private LinearLayout content;
    private LinearLayout currentGroup;
    private Route route = Route.HOME;
    private OnBackPressedCallback backCallback;

    private final ActivityResultLauncher<String> settingsDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("application/json"), uri -> {
                if (uri == null) return;
                AppExecutors.io().execute(() -> write(uri, vm.exportJson()));
            });
    private final ActivityResultLauncher<String> diagnosticsDocument = registerForActivityResult(
            new ActivityResultContracts.CreateDocument("text/plain"), uri -> {
                if (uri == null) return;
                AppExecutors.io().execute(() -> write(uri, vm.buildDiagnostics()));
            });
    private final ActivityResultLauncher<String[]> openDocument = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null) return;
                AppExecutors.io().execute(() -> importSettings(uri));
            });

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        appContext = requireContext().getApplicationContext();
        vm = new ViewModelProvider(requireActivity()).get(SettingsViewModel.class);
        if (savedInstanceState != null) {
            try { route = Route.valueOf(savedInstanceState.getString("route", Route.HOME.name())); }
            catch (IllegalArgumentException ignored) { route = Route.HOME; }
        }
        backCallback = new OnBackPressedCallback(false) {
            @Override public void handleOnBackPressed() { show(Route.HOME); }
        };
        requireActivity().getOnBackPressedDispatcher().addCallback(this, backCallback);
    }

    @NonNull @Override public View onCreateView(@NonNull LayoutInflater inflater,
                                                @Nullable ViewGroup container,
                                                @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        toolbar = view.findViewById(R.id.settings_toolbar);
        content = view.findViewById(R.id.settings_content);
        if (vm == null) {
            vm = new ViewModelProvider(requireActivity()).get(SettingsViewModel.class);
        }
        toolbar.setNavigationOnClickListener(ignored -> show(Route.HOME));
        vm.getSettingsLive().observe(getViewLifecycleOwner(), ignored -> render());
        vm.getSystemStatus().observe(getViewLifecycleOwner(), ignored -> {
            if (route == Route.ADVANCED_ABOUT) render();
        });
        render();
    }

    @Override public void onResume() {
        super.onResume();
        vm.refreshStatus();
        updateBackCallback();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putString("route", route.name());
        super.onSaveInstanceState(outState);
    }

    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        updateBackCallback();
    }

    /** The other tabs share this activity, so back is only ours while Settings is showing. */
    private void updateBackCallback() { backCallback.setEnabled(route != Route.HOME && !isHidden()); }

    private void show(Route next) {
        route = next;
        updateBackCallback();
        vm.refreshStatus();
        render();
    }

    private void render() {
        if (content == null) return;
        content.removeAllViews();
        currentGroup = null;
        AppSettings settings = vm.getSettingsValue();
        toolbar.setNavigationIcon(route == Route.HOME ? null : getDrawable(R.drawable.ic_arrow_back));
        toolbar.setNavigationContentDescription(R.string.back);
        toolbar.setTitle(title(route));
        toolbar.setTitleTextAppearance(requireContext(), route == Route.HOME
                ? R.style.TextAppearance_KDownloader_Display
                : R.style.TextAppearance_KDownloader_HeadlineSmall);
        switch (route) {
            case HOME: home(); break;
            case DOWNLOADS: downloads(settings.getDownload(), settings.getBehavior()); break;
            case APPEARANCE: appearance(settings.getAppearance()); break;
            case NETWORK: network(settings.getNetwork()); break;
            case ADVANCED_ABOUT: advancedAbout(); break;
        }
    }

    private void home() {
        category("Downloads & Quality", "Video quality, audio format and parallel downloads",
                R.drawable.ic_video_library, Route.DOWNLOADS);
        category("Appearance", "Theme, colors, contrast and motion", R.drawable.ic_palette, Route.APPEARANCE);
        category("Network & Connection", "Wi-Fi only and proxy", R.drawable.ic_wifi, Route.NETWORK);
        category("Advanced & About", "Background status, backup, app and engine info", R.drawable.ic_tune,
                Route.ADVANCED_ABOUT);
    }

    private void downloads(DownloadSettings d, BehaviorSettings b) {
        group("Quality and format");
        choice("Default video quality", VideoQuality.values(), d.getVideoQuality(), true,
                v -> vm.setDownload(d.withVideoQuality(v)));
        choice("Audio format", AudioFormat.values(), d.getAudioFormat(), true,
                v -> vm.setDownload(d.withAudioFormat(v)));
        note("The default quality is highlighted when you open a link. You can still pick any other.");

        group("Queue");
        slider("Simultaneous downloads", b.getMaxSimultaneousDownloads(), 1, 5,
                v -> vm.setBehavior(b.withMaxSimultaneousDownloads(v)));

        group("Files");
        note("Saved in Download/KDownloader");
        action("Clear temporary files", "In use: " + sizeOrNothing(vm.recoverableTempBytes()),
                R.drawable.ic_delete,
                () -> confirm("Clear temporary files?",
                        "This removes cached thumbnails and leftovers. Your downloads are not deleted.", "Clear",
                        () -> AppExecutors.io().execute(() -> {
                            vm.clearTempFiles();
                            AppExecutors.main().execute(() -> { if (isAdded()) render(); });
                        })));
    }

    private void appearance(AppearanceSettings a) {
        group("Theme and colors");
        choice("Theme", AppTheme.values(), a.getTheme(), true, v -> vm.setAppearance(a.withTheme(v)));
        if (DynamicColors.isDynamicColorAvailable()) {
            toggle("Dynamic color", "Use colors from your wallpaper", a.getDynamicColor(), true,
                    v -> vm.setAppearance(a.withDynamicColor(v)));
        }

        group("Accessibility");
        toggle("High contrast", "Stronger contrast for text and controls", a.getHighContrast(), true,
                v -> vm.setAppearance(a.withHighContrast(v)));
        toggle("Reduce animations", "Fewer transitions and motion effects", a.getReduceAnimations(), true,
                v -> vm.setAppearance(a.withReduceAnimations(v)));
    }

    private void network(NetworkSettings n) {
        group("Connection");
        toggle("Download on Wi-Fi only", "Downloads stop if the connection switches to mobile data",
                n.getAllowedNetworks() == NetworkType.WIFI_ONLY, true,
                v -> vm.setNetwork(n.withAllowedNetworks(v ? NetworkType.WIFI_ONLY : NetworkType.ANY)));

        group("Proxy");
        choice("Proxy type", ProxyType.values(), n.getProxyType(), true,
                v -> vm.setNetwork(n.withProxyType(v)));
        if (n.getProxyType() == ProxyType.DISABLED) return;
        text("Host", n.getProxyHost(), false, false, v -> vm.setNetwork(n.withProxyHost(v.trim())), true,
                n.getProxyHost().isEmpty() ? "Not set" : null, "proxy.example.com",
                value -> ProxyValidator.isValidHost(value) ? null : "Enter a valid host or IP address");
        text("Port", n.getProxyPort() == 0 ? "" : Integer.toString(n.getProxyPort()), true, false,
                v -> vm.setNetwork(n.withProxyPort(Integer.parseInt(v))), true,
                n.getProxyPort() == 0 ? "Not set" : null, "1-65535", SettingsFragment::portError);
        text("Username (optional)", n.getProxyUsername(), false, false, v -> vm.setNetwork(n.withProxyUsername(v)), true,
                n.getProxyUsername().isEmpty() ? "Not set" : null, "", value -> null);
        text("Password (optional)", "", false, true, vm::setProxyPassword, true,
                n.getProxyPasswordSet() ? "Saved and encrypted" : "Not set", "", value -> null);
        boolean canTest = ProxyValidator.isValidHost(n.getProxyHost()) && ProxyValidator.isValidPort(n.getProxyPort());
        View test = action("Test connection", canTest ? null : "Set the host and port first", 0,
                () -> testProxy(n.getProxyHost(), n.getProxyPort()));
        test.setEnabled(canTest);
        test.setAlpha(canTest ? 1f : .38f);
        note("Links and downloads go through the proxy. Online thumbnails are not loaded while it is on. Engine updates still connect directly.");
    }

    private void advancedAbout() {
        group("Background");
        SystemStatus.Snapshot s = vm.getSystemStatus().getValue();
        if (s == null) s = new SystemStatus.Snapshot(false, false);
        status("Background activity", !s.getBackgroundRestricted(), "Allowed", "Restricted",
                () -> launch(vm.getSystem().appDetailsSettingsIntent()));
        status("Battery optimization exemption", s.getIgnoringBatteryOptimizations(), "Granted",
                "Not granted", () -> launch(vm.getSystem().batteryOptimizationSettingsIntent()));

        group("Backup and data");
        action("Export settings", "Save preferences to a file", 0,
                () -> settingsDocument.launch("kdownloader-settings.json"));
        action("Import settings", "Restore preferences from a file", 0,
                () -> openDocument.launch(new String[]{"application/json", "text/plain"}));
        action("Export diagnostics", "App, engine and device details for a bug report", 0,
                () -> diagnosticsDocument.launch("kdownloader-diagnostics.txt"));
        action("Clear download history", null, R.drawable.ic_delete,
                () -> confirm("Clear download history?", "Downloaded files are not deleted.", "Clear",
                        vm::clearHistory));
        action("Reset all settings", "Restore the default configuration", R.drawable.ic_restart_alt,
                () -> confirm("Reset all settings?", "Your downloads and history are not deleted.", "Reset",
                        vm::resetAll));

        group("About");
        action("App version",
                "KDownloader " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")", 0, null);
        action("Download engine", "yt-dlp " + vm.engineVersion(), 0, null);
        action("Open source licenses", "KDownloader is free software under GPL-3.0", 0, this::showLicenses);
    }

    private void showLicenses() {
        String[] names = {"KDownloader · GPL-3.0", "youtubedl-android · GPL-3.0", "yt-dlp · Unlicense",
                "FFmpeg · LGPL-2.1 / GPL-2.0", "AndroidX and Material Components · Apache-2.0",
                "Glide · BSD, MIT and Apache-2.0", "Inter · OFL-1.1"};
        String[] links = {"https://www.gnu.org/licenses/gpl-3.0.html", "https://github.com/yausername/youtubedl-android",
                "https://github.com/yt-dlp/yt-dlp", "https://ffmpeg.org/legal.html",
                "https://github.com/material-components/material-components-android",
                "https://github.com/bumptech/glide", "https://github.com/rsms/inter"};
        new MaterialAlertDialogBuilder(requireContext()).setTitle("Open source licenses")
                .setItems(names, (dialog, which) -> openUrl(links[which]))
                .setNegativeButton("Close", null).show();
    }

    private void category(String title, String subtitle, int icon, Route target) { action(title, subtitle, icon, () -> show(target)); }

    private static String sizeOrNothing(long bytes) { return bytes <= 0 ? "nothing" : Formats.formatBytes(bytes); }

    private static String portError(String value) {
        try {
            if (ProxyValidator.isValidPort(Integer.parseInt(value))) return null;
        } catch (NumberFormatException ignored) {
            // Falls through to the same message.
        }
        return "Enter a number from 1 to 65535";
    }

    private <T extends Enum<T> & SettingOption> void choice(String title, T[] values, T selected,
                                                              boolean enabled, Consumer<T> change) {
        addPreference(new SingleChoicePreferenceView<>(
                requireContext(), title, values, selected, enabled, change));
    }

    private void toggle(String title, String subtitle, boolean checked, boolean enabled, Consumer<Boolean> change) {
        addPreference(new SwitchPreferenceView(requireContext(), title, subtitle, checked, enabled, change));
    }

    private View action(String title, String subtitle, int icon, Runnable click) {
        ClickablePreferenceView row = new ClickablePreferenceView(requireContext(), title, subtitle, icon, click);
        addPreference(row);
        return row;
    }

    private void text(String title, String value, boolean numeric, boolean password, Consumer<String> change,
                      boolean enabled, String summary, String placeholder, Function<String, String> validate) {
        addPreference(new TextEntryPreferenceView(requireContext(), title, value, numeric, password,
                enabled, summary, placeholder, validate, change));
    }

    private void testProxy(String host, int port) {
        Toast.makeText(requireContext(), "Testing…", Toast.LENGTH_SHORT).show();
        AppExecutors.io().execute(() -> {
            String result;
            try (Socket socket = new Socket()) {
                socket.connect(new InetSocketAddress(host, port), 5000);
                result = "The proxy is reachable";
            } catch (Exception error) {
                result = "Could not reach " + host + ":" + port;
            }
            toast(result);
        });
    }

    private void slider(String title, int value, int min, int max, Consumer<Integer> change) {
        addPreference(new IntSliderPreferenceView(requireContext(), title, value, min, max, change));
    }

    private void group(String title) {
        content.addView(new PreferenceGroupTitleView(requireContext(), title));
        startGroup();
    }

    private void note(String text) { addPreference(new PreferenceNoteView(requireContext(), text)); }

    private void startGroup() {
        MaterialCardView card = (MaterialCardView) getLayoutInflater().inflate(
                R.layout.view_settings_group, content, false);
        currentGroup = card.findViewById(R.id.settings_group_rows);
        content.addView(card);
    }

    private void addPreference(View preference) {
        if (currentGroup == null) startGroup();
        if (currentGroup.getChildCount() > 0) {
            getLayoutInflater().inflate(R.layout.view_settings_divider, currentGroup, true);
        }
        currentGroup.addView(preference, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private void status(String title, boolean ok, String okText, String notOkText, Runnable action) {
        action(title, ok ? okText : notOkText + ". Tap to open settings",
                ok ? R.drawable.ic_check_circle : R.drawable.ic_error_outline, action);
    }

    private void confirm(String title, String message, String confirmLabel, Runnable action) {
        ConfirmDialogView.show(requireContext(), title, message, confirmLabel, action);
    }

    private void launch(Intent intent) {
        if (intent == null) return;
        try {
            startActivity(intent);
        } catch (Throwable e) {
            Toast.makeText(requireContext(), "No app can handle this action", Toast.LENGTH_SHORT).show();
        }
    }

    private void openUrl(String url) { launch(new Intent(Intent.ACTION_VIEW, Uri.parse(url))); }

    private Drawable getDrawable(int id) { return ContextCompat.getDrawable(requireContext(), id); }

    private String title(Route r) {
        switch (r) {
            case HOME: return "Settings";
            case DOWNLOADS: return "Downloads & Quality";
            case APPEARANCE: return "Appearance";
            case NETWORK: return "Network & Connection";
            case ADVANCED_ABOUT: return "Advanced & About";
            default: throw new IllegalArgumentException("Unknown settings route: " + r);
        }
    }

    private void write(Uri uri, String text) {
        try (OutputStream out = appContext.getContentResolver().openOutputStream(uri)) {
            if (out == null) throw new IOException("No output stream");
            out.write(text.getBytes(StandardCharsets.UTF_8));
            toast("Saved");
        } catch (Exception error) {
            toast("Could not save the file");
        }
    }

    private void importSettings(Uri uri) {
        try (InputStream in = appContext.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("No input stream");
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            int count;
            while ((count = in.read(buffer)) != -1) {
                bytes.write(buffer, 0, count);
                if (bytes.size() > MAX_IMPORT_BYTES) {
                    toast("This file is not a valid settings export.");
                    return;
                }
            }
            toast(vm.importJson(new String(bytes.toByteArray(), StandardCharsets.UTF_8)).getMessage());
        } catch (Exception error) {
            toast("Could not read the file");
        }
    }

    /** Safe to call from any thread, and after the screen is gone. */
    private void toast(String message) {
        AppExecutors.main().execute(() -> Toast.makeText(appContext, message, Toast.LENGTH_LONG).show());
    }
}
