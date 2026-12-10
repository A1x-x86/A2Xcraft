package net.kdt.pojavlaunch.fragments;

import static net.kdt.pojavlaunch.Tools.dialogOnUiThread;
import static net.kdt.pojavlaunch.Tools.hasMods;
import static net.kdt.pojavlaunch.Tools.hasNoOnlineProfileDialog;
import static net.kdt.pojavlaunch.Tools.hasOnlineProfile;
import static net.kdt.pojavlaunch.Tools.openPath;
import static net.kdt.pojavlaunch.Tools.runOnUiThread;
import static net.kdt.pojavlaunch.Tools.shareLog;

import android.app.Dialog;
import android.app.ActivityManager;
import android.os.Build;
import android.util.DisplayMetrics;
import android.graphics.Color;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.animation.ObjectAnimator;
import android.animation.AnimatorSet;
import android.view.animation.DecelerateInterpolator;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcVersionSpinner;

import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.SwipeViewFlipper;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.modloaders.LWJGL3ifyUtils;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.util.List;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.discord_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mModrinthModsButton = view.findViewById(R.id.modrinth_mods_button);
        Button bedrockButton = view.findViewById(R.id.bedrock_button);
        bedrockButton.setOnClickListener(v -> {
            Intent intent = requireContext().getPackageManager()
                    .getLaunchIntentForPackage("com.mojang.minecraftpe");

            if (intent != null) {
                startActivity(intent);
            } else {
                Toast.makeText(requireContext(),
                        "Minecraft Bedrock is not installed or cannot be opened.",
                        Toast.LENGTH_LONG).show();
            }
        });

        mModrinthModsButton.setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), SearchModFragment.class, SearchModFragment.TAG, null));

        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        Button aboutButton = view.findViewById(R.id.about_a2x_button);
        aboutButton.setOnClickListener(v ->
                new AlertDialog.Builder(requireContext())
                        .setTitle("A2XCRAFT")
                        .setMessage("YOUR WORLD. YOUR ADVENTURE.\\n\\nCreated by Asish\\n\\nBased on Amethyst / PojavLauncher.\\n\\nA2XCraft - Minecraft Java Launcher")
                        .setPositiveButton("CLOSE", null)
                        .show());


        SwipeViewFlipper flipper = view.findViewById(R.id.edition_flipper);
        TextView editionIndicator = view.findViewById(R.id.edition_indicator);

        flipper.setInAnimation(requireContext(), android.R.anim.slide_in_left);
        flipper.setOutAnimation(requireContext(), android.R.anim.slide_out_right);

        flipper.setOnSwipeListener(direction -> {
            if (direction > 0 && flipper.getDisplayedChild() == 0) {
                flipper.setInAnimation(requireContext(), android.R.anim.slide_in_left);
                flipper.setOutAnimation(requireContext(), android.R.anim.slide_out_right);
                flipper.setDisplayedChild(1);
                editionIndicator.setText("○ JAVA     ● BEDROCK");
            } else if (direction < 0 && flipper.getDisplayedChild() == 1) {
                flipper.setInAnimation(requireContext(), android.R.anim.slide_in_left);
                flipper.setOutAnimation(requireContext(), android.R.anim.slide_out_right);
                flipper.setDisplayedChild(0);
                editionIndicator.setText("● JAVA     ○ BEDROCK");
            }
        });

        Button bedrockInstall = view.findViewById(R.id.bedrock_install_button);
        Button bedrockPlay = view.findViewById(R.id.bedrock_play_page_button);
        TextView bedrockStatus = view.findViewById(R.id.bedrock_status);

        bedrockInstall.setOnClickListener(v -> {
            Intent storeIntent = new Intent(Intent.ACTION_VIEW,
                    android.net.Uri.parse("market://details?id=com.mojang.minecraftpe"));
            try {
                startActivity(storeIntent);
            } catch (Exception e) {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        android.net.Uri.parse("https://play.google.com/store/apps/details?id=com.mojang.minecraftpe")));
            }
        });

        Runnable updateBedrockStatus = () -> {
            boolean installed = requireContext().getPackageManager()
                    .getLaunchIntentForPackage("com.mojang.minecraftpe") != null;
            bedrockStatus.setText(installed
                    ? "Minecraft Bedrock is installed!"
                    : "Minecraft Bedrock is not installed.");
            bedrockInstall.setVisibility(installed ? View.GONE : View.VISIBLE);
            bedrockPlay.setEnabled(installed);
        };

        bedrockPlay.setOnClickListener(v -> {
            Intent game = requireContext().getPackageManager()
                    .getLaunchIntentForPackage("com.mojang.minecraftpe");
            if (game != null) startActivity(game);
            else Toast.makeText(requireContext(), "Install Minecraft Bedrock first.", Toast.LENGTH_LONG).show();
        });

        updateBedrockStatus.run();

        animateDashboard(view);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        Button mOptimizationButton = view.findViewById(R.id.device_optimization_button);
        mOptimizationButton.setOnClickListener(v -> showA2XDeviceOptimization());

        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), Tools.URL_HOME));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), getString(R.string.discord_invite)));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        if (hasOnlineProfile()) {
            mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
            mInstallJarButton.setOnLongClickListener(v -> {
                runInstallerWithConfirmation(true);
                return true;
            });
        } else mInstallJarButton.setOnClickListener(v -> hasNoOnlineProfileDialog(requireActivity()));
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        mPlayButton.setOnClickListener(v -> {
            if (Tools.hasMods("sodium") &&
                    !LauncherPreferences.DEFAULT_PREF.getBoolean("sodium_override", false)) {
                AlertDialog sodiumWarningDialog = new AlertDialog.Builder(requireContext())
                        .setTitle(R.string.sodium_warning_title)
                        .setMessage(R.string.sodium_warning_message)
                        .setNeutralButton(R.string.delete_sodium, (d,w)-> {
                            Tools.deleteSodiumMods();
                            ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
                        })
                        .create();
                sodiumWarningDialog.show();
            } else {
                ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
            }
        });

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> {
            if (Tools.isDemoProfile(v.getContext())){ // Say a different message when on demo profile since they might see the hidden demo folder
                hasNoOnlineProfileDialog(getActivity(), getString(R.string.demo_unsupported), getString(R.string.change_account));
            } else if (!hasOnlineProfile()) { // Otherwise display the generic pop-up to log in
                hasNoOnlineProfileDialog(requireActivity());
            } else openPath(v.getContext(), getCurrentProfileDirectory(), false);

        });


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }



    private void animateDashboard(View root) {
        int[] ids = {
                R.id.custom_control_button,
                R.id.modrinth_mods_button,
                R.id.install_jar_button,
                R.id.device_optimization_button,
                R.id.open_files_button,
                R.id.share_logs_button,
                R.id.news_button,
                R.id.discord_button,
                R.id.about_a2x_button,
                R.id.bedrock_button
        };

        for (int i = 0; i < ids.length; i++) {
            View item = root.findViewById(ids[i]);
            if (item == null) continue;

            item.setAlpha(0f);
            item.setTranslationY(24f);
            item.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(i * 65L)
                    .setDuration(450)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();

            item.setOnTouchListener((v, event) -> {
                if (event.getAction() == android.view.MotionEvent.ACTION_DOWN) {
                    v.animate().scaleX(0.97f).scaleY(0.97f)
                            .setDuration(90).start();
                } else if (event.getAction() == android.view.MotionEvent.ACTION_UP ||
                        event.getAction() == android.view.MotionEvent.ACTION_CANCEL) {
                    v.animate().scaleX(1f).scaleY(1f)
                            .setDuration(130).start();
                }
                return false;
            });
        }

        View play = root.findViewById(R.id.play_button);
        if (play != null) {
            ObjectAnimator pulse = ObjectAnimator.ofFloat(play, "alpha", 1f, 0.78f, 1f);
            pulse.setDuration(1800);
            pulse.setRepeatCount(ObjectAnimator.INFINITE);
            pulse.setInterpolator(new DecelerateInterpolator());
            pulse.start();
        }
    }

    private void showA2XDeviceOptimization() {
        android.content.Context context = requireContext();

        int totalRam = Tools.getTotalDeviceMemory(context);

        ActivityManager.MemoryInfo memoryInfo = new ActivityManager.MemoryInfo();
        ActivityManager activityManager =
                (ActivityManager) context.getSystemService(android.content.Context.ACTIVITY_SERVICE);
        activityManager.getMemoryInfo(memoryInfo);

        int availableRam = (int) (memoryInfo.availMem / (1024 * 1024));
        int cpuCores = Runtime.getRuntime().availableProcessors();

        int recommendedRam;
        if (totalRam < 1024) recommendedRam = 296;
        else if (totalRam < 1536) recommendedRam = 448;
        else if (totalRam < 2048) recommendedRam = 656;
        else if (Build.SUPPORTED_64_BIT_ABIS.length == 0) recommendedRam = 696;
        else if (totalRam < 3064) recommendedRam = 936;
        else if (totalRam < 4096) recommendedRam = 1024;
        else if (totalRam < 6144) recommendedRam = 1144;
        else recommendedRam = 1536;

        DisplayMetrics metrics = context.getResources().getDisplayMetrics();
        int minSide = Math.min(metrics.widthPixels, metrics.heightPixels);
        int targetSide = totalRam >= 6144 && cpuCores >= 8 ? 1080 : 720;

        int resolution = 100;
        if (minSide > targetSide) {
            float ratio = 100f * targetSide / minSide;
            int increment = context.getResources().getInteger(
                    R.integer.resolution_seekbar_increment);
            resolution = (int) (Math.ceil(ratio / increment) * increment);
            resolution = Math.max(25, Math.min(100, resolution));
        }

        final int recommendedResolution = resolution;

        String details =
                "DEVICE ANALYSIS\\n\\n" +
                "Total RAM: " + totalRam + " MB\\n" +
                "Available RAM: " + availableRam + " MB\\n" +
                "CPU Cores: " + cpuCores + "\\n" +
                "Android: " + Build.VERSION.RELEASE + "\\n\\n" +
                "RECOMMENDED SETTINGS\\n" +
                "Minecraft RAM: " + recommendedRam + " MB\\n" +
                "Resolution: " + resolution + "%\\n\\n" +
                "Apply these settings?";

        new AlertDialog.Builder(context)
                .setTitle("A2X SMART OPTIMIZATION")
                .setMessage(details)
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("OPTIMIZE NOW", (dialog, which) -> {
                    LauncherPreferences.DEFAULT_PREF.edit()
                            .putInt("allocation", recommendedRam)
                            .putInt("resolutionRatio", recommendedResolution)
                            .apply();

                    LauncherPreferences.PREF_RAM_ALLOCATION = recommendedRam;
                    LauncherPreferences.PREF_SCALE_FACTOR = recommendedResolution / 100f;

                    new AlertDialog.Builder(context)
                            .setTitle("OPTIMIZATION COMPLETE")
                            .setMessage("A2X settings applied successfully!\\n\\nRestart the game to use the new settings.")
                            .setPositiveButton("OK", null)
                            .show();
                })
                .show();
    }

    private File getCurrentProfileDirectory() {
        String currentProfile = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null);
        if(!Tools.isValidString(currentProfile)) return new File(Tools.DIR_GAME_NEW);
        LauncherProfiles.load();
        MinecraftProfile profileObject = LauncherProfiles.mainProfileJson.profiles.get(currentProfile);
        if(profileObject == null) return new File(Tools.DIR_GAME_NEW);
        return Tools.getGameDirPath(profileObject);
    }

    @Override
    public void onResume() {
        super.onResume();
        mVersionSpinner.reloadProfiles();
    }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0)
            Tools.installMod(requireActivity(), isCustomArgs);
        else
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }
}
