package com.bloqueads.view;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.bloqueads.model.UserPreferences;
import com.bloqueads.network.BlocklistUpdater;

import java.io.IOException;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 100% programmatic matte-dark modal dialogs for BloqueAds settings:
 * auto-start on boot, domain whitelist, per-app split tunneling, and online blocklist updates.
 */
public final class SettingsDialogs {

    private static final int COLOR_SURFACE = Color.parseColor("#181A1E");
    private static final int COLOR_ROW_BG = Color.parseColor("#1E2025");
    private static final int COLOR_BORDER = Color.parseColor("#2A2D35");
    private static final int COLOR_DIVIDER = Color.parseColor("#252830");
    private static final int COLOR_INK_PRIMARY = Color.parseColor("#F2F1EC");
    private static final int COLOR_INK_SECONDARY = Color.parseColor("#9B9EA6");
    private static final int COLOR_INK_MUTED = Color.parseColor("#6E717A");
    private static final int COLOR_EMERALD = Color.parseColor("#6EC4A7");
    private static final int COLOR_CRIMSON = Color.parseColor("#DE7B7B");
    private static final String KOFI_URL = "https://ko-fi.com/andrewfariasdev";

    public interface Callbacks {
        void onRulesUpdated();
        void onExcludedAppsUpdated();
    }

    private SettingsDialogs() {
    }

    public static void showSettingsMenu(final Activity activity, final Callbacks callbacks) {
        if (activity.isFinishing()) {
            return;
        }

        LinearLayout container = createDialogRoot(activity);

        TextView title = createTitleView(activity, "Ajustes");
        container.addView(title);

        // 1. Auto-start toggle row
        LinearLayout autoRow = createRowCard(activity);
        autoRow.setOrientation(LinearLayout.HORIZONTAL);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout autoTextCol = new LinearLayout(activity);
        autoTextCol.setOrientation(LinearLayout.VERTICAL);
        autoTextCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        autoTextCol.addView(createRowTitle(activity, "Inicio autom\u00e1tico"));
        autoTextCol.addView(createRowSubtitle(activity, "Activar VPN al encender el tel\u00e9fono"));

        final Switch autoSwitch = new Switch(activity);
        autoSwitch.setChecked(UserPreferences.isAutoStartEnabled(activity));
        autoSwitch.setOnCheckedChangeListener((buttonView, isChecked) ->
                UserPreferences.setAutoStartEnabled(activity, isChecked));

        autoRow.addView(autoTextCol);
        autoRow.addView(autoSwitch);
        container.addView(autoRow);

        // 2. Domain whitelist row
        final TextView whitelistSub = createRowSubtitle(
                activity,
                formatCount(UserPreferences.getWhitelist(activity).size(), "dominio permitido", "dominios permitidos")
        );
        LinearLayout whitelistRow = createActionRow(activity, "Lista blanca de dominios", whitelistSub);
        container.addView(whitelistRow);

        // 3. Excluded apps (split tunneling) row
        final TextView excludedSub = createRowSubtitle(
                activity,
                formatCount(UserPreferences.getExcludedApps(activity).size(), "app excluida", "apps excluidas")
        );
        LinearLayout excludedRow = createActionRow(activity, "Apps excluidas (Split Tunnel)", excludedSub);
        container.addView(excludedRow);

        // 4. Online blocklist update row
        final TextView updateSub = createRowSubtitle(activity, formatLastUpdate(activity));
        final LinearLayout updateRow = createActionRow(activity, "Actualizar filtros en l\u00ednea", updateSub);
        container.addView(updateRow);

        // 5. Support / Ko-fi row
        TextView supportSub = createRowSubtitle(activity, "Donar en Ko-fi \u00b7 ko-fi.com/andrewfariasdev");
        supportSub.setTextColor(COLOR_EMERALD);
        LinearLayout supportRow = createActionRow(activity, "Apoyar el proyecto", supportSub);
        container.addView(supportRow);

        // Close button
        TextView closeBtn = createPillTextButton(activity, "Cerrar", Color.parseColor("#252830"), COLOR_INK_PRIMARY);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        closeParams.topMargin = dp(activity, 8);
        closeBtn.setLayoutParams(closeParams);
        container.addView(closeBtn);

        final AlertDialog dialog = buildStyledDialog(activity, container);

        whitelistRow.setOnClickListener(v -> showWhitelistDialog(activity, () -> {
            whitelistSub.setText(formatCount(
                    UserPreferences.getWhitelist(activity).size(),
                    "dominio permitido",
                    "dominios permitidos"
            ));
            if (callbacks != null) {
                callbacks.onRulesUpdated();
            }
        }));

        excludedRow.setOnClickListener(v -> showExcludedAppsDialog(activity, () -> {
            excludedSub.setText(formatCount(
                    UserPreferences.getExcludedApps(activity).size(),
                    "app excluida",
                    "apps excluidas"
            ));
            if (callbacks != null) {
                callbacks.onExcludedAppsUpdated();
            }
        }));

        final boolean[] updating = {false};
        updateRow.setOnClickListener(v -> {
            if (updating[0]) {
                return;
            }
            updating[0] = true;
            updateSub.setText("Descargando listas actualizadas...");
            updateSub.setTextColor(COLOR_EMERALD);

            new Thread(() -> {
                try {
                    final int count = BlocklistUpdater.updateBlocklist(activity);
                    new Handler(Looper.getMainLooper()).post(() -> {
                        updating[0] = false;
                        if (!activity.isFinishing()) {
                            updateSub.setText("Actualizado (" + count + " dominios)");
                            updateSub.setTextColor(COLOR_EMERALD);
                        }
                        if (callbacks != null) {
                            callbacks.onRulesUpdated();
                        }
                    });
                } catch (final IOException e) {
                    new Handler(Looper.getMainLooper()).post(() -> {
                        updating[0] = false;
                        if (!activity.isFinishing()) {
                            updateSub.setText("Error al actualizar: " + e.getMessage());
                            updateSub.setTextColor(COLOR_CRIMSON);
                        }
                    });
                }
            }, "BlocklistUpdateThread").start();
        });

        supportRow.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(KOFI_URL));
            try {
                activity.startActivity(intent);
            } catch (ActivityNotFoundException e) {
                Toast.makeText(activity, "No se encontr\u00f3 un navegador para abrir " + KOFI_URL, Toast.LENGTH_SHORT).show();
            }
        });

        closeBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private static void showWhitelistDialog(final Activity activity, final Runnable onChanged) {
        LinearLayout container = createDialogRoot(activity);
        container.addView(createTitleView(activity, "Lista blanca"));

        LinearLayout inputRow = new LinearLayout(activity);
        inputRow.setOrientation(LinearLayout.HORIZONTAL);
        inputRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams inputRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        inputRowParams.bottomMargin = dp(activity, 12);
        inputRow.setLayoutParams(inputRowParams);

        final EditText domainInput = new EditText(activity);
        domainInput.setHint("ejemplo.com");
        domainInput.setHintTextColor(COLOR_INK_MUTED);
        domainInput.setTextColor(COLOR_INK_PRIMARY);
        domainInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        domainInput.setSingleLine(true);
        domainInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        GradientDrawable inputBg = new GradientDrawable();
        inputBg.setColor(COLOR_ROW_BG);
        inputBg.setCornerRadius(dp(activity, 12));
        inputBg.setStroke(dp(activity, 1), COLOR_BORDER);
        domainInput.setBackground(inputBg);
        domainInput.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inputParams.setMarginEnd(dp(activity, 8));
        domainInput.setLayoutParams(inputParams);

        TextView addBtn = createPillTextButton(activity, "Agregar", COLOR_INK_PRIMARY, Color.parseColor("#111214"));
        inputRow.addView(domainInput);
        inputRow.addView(addBtn);
        container.addView(inputRow);

        ScrollView listScroll = new ScrollView(activity);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(activity, 240)
        );
        scrollParams.bottomMargin = dp(activity, 12);
        listScroll.setLayoutParams(scrollParams);

        final LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(listContainer);
        container.addView(listScroll);

        final Runnable[] rebuildList = new Runnable[1];
        rebuildList[0] = () -> {
            listContainer.removeAllViews();
            List<String> items = new ArrayList<>(UserPreferences.getWhitelist(activity));
            Collections.sort(items);
            if (items.isEmpty()) {
                TextView empty = createRowSubtitle(activity, "Sin dominios en lista blanca");
                empty.setPadding(dp(activity, 4), dp(activity, 16), dp(activity, 4), dp(activity, 16));
                listContainer.addView(empty);
                return;
            }
            for (final String domain : items) {
                LinearLayout itemRow = createRowCard(activity);
                itemRow.setOrientation(LinearLayout.HORIZONTAL);
                itemRow.setGravity(Gravity.CENTER_VERTICAL);

                TextView domText = createRowTitle(activity, domain);
                domText.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                domText.setSingleLine(true);
                domText.setEllipsize(TextUtils.TruncateAt.MIDDLE);

                TextView removeBtn = new TextView(activity);
                removeBtn.setText("Quitar");
                removeBtn.setTextColor(COLOR_CRIMSON);
                removeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
                removeBtn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
                removeBtn.setPadding(dp(activity, 10), dp(activity, 4), dp(activity, 4), dp(activity, 4));
                removeBtn.setOnClickListener(v -> {
                    if (UserPreferences.removeWhitelistDomain(activity, domain)) {
                        rebuildList[0].run();
                        if (onChanged != null) {
                            onChanged.run();
                        }
                    }
                });

                itemRow.addView(domText);
                itemRow.addView(removeBtn);
                listContainer.addView(itemRow);
            }
        };
        rebuildList[0].run();

        addBtn.setOnClickListener(v -> {
            String raw = domainInput.getText().toString();
            if (UserPreferences.addWhitelistDomain(activity, raw)) {
                domainInput.setText("");
                rebuildList[0].run();
                if (onChanged != null) {
                    onChanged.run();
                }
            }
        });

        TextView doneBtn = createPillTextButton(activity, "Listo", Color.parseColor("#252830"), COLOR_INK_PRIMARY);
        container.addView(doneBtn);

        final AlertDialog dialog = buildStyledDialog(activity, container);
        doneBtn.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
    }

    private static void showExcludedAppsDialog(final Activity activity, final Runnable onSaved) {
        LinearLayout container = createDialogRoot(activity);
        container.addView(createTitleView(activity, "Apps excluidas"));

        TextView hint = createRowSubtitle(
                activity,
                "Las apps marcadas no pasar\u00e1n por la VPN de BloqueAds."
        );
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        hintParams.bottomMargin = dp(activity, 12);
        hint.setLayoutParams(hintParams);
        container.addView(hint);

        ScrollView listScroll = new ScrollView(activity);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(activity, 300)
        );
        scrollParams.bottomMargin = dp(activity, 14);
        listScroll.setLayoutParams(scrollParams);

        final LinearLayout listContainer = new LinearLayout(activity);
        listContainer.setOrientation(LinearLayout.VERTICAL);
        listScroll.addView(listContainer);
        container.addView(listScroll);

        TextView loadingView = createRowSubtitle(activity, "Cargando aplicaciones instaladas...");
        loadingView.setPadding(dp(activity, 4), dp(activity, 16), dp(activity, 4), dp(activity, 16));
        listContainer.addView(loadingView);

        final Set<String> selected = new HashSet<>(UserPreferences.getExcludedApps(activity));

        LinearLayout btnRow = new LinearLayout(activity);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView cancelBtn = createPillTextButton(activity, "Cancelar", Color.parseColor("#252830"), COLOR_INK_SECONDARY);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        cancelParams.setMarginEnd(dp(activity, 8));
        cancelBtn.setLayoutParams(cancelParams);

        TextView saveBtn = createPillTextButton(activity, "Guardar", COLOR_INK_PRIMARY, Color.parseColor("#111214"));
        saveBtn.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        btnRow.addView(cancelBtn);
        btnRow.addView(saveBtn);
        container.addView(btnRow);

        final AlertDialog dialog = buildStyledDialog(activity, container);

        new Thread(() -> {
            final List<AppEntry> apps = loadLauncherApps(activity);
            new Handler(Looper.getMainLooper()).post(() -> {
                if (activity.isFinishing() || !dialog.isShowing()) {
                    return;
                }
                listContainer.removeAllViews();
                if (apps.isEmpty()) {
                    listContainer.addView(createRowSubtitle(activity, "No se encontraron aplicaciones."));
                    return;
                }
                for (final AppEntry entry : apps) {
                    LinearLayout itemRow = createRowCard(activity);
                    itemRow.setOrientation(LinearLayout.HORIZONTAL);
                    itemRow.setGravity(Gravity.CENTER_VERTICAL);

                    LinearLayout textCol = new LinearLayout(activity);
                    textCol.setOrientation(LinearLayout.VERTICAL);
                    textCol.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                    TextView labelView = createRowTitle(activity, entry.label);
                    labelView.setSingleLine(true);
                    labelView.setEllipsize(TextUtils.TruncateAt.END);
                    TextView pkgView = createRowSubtitle(activity, entry.packageName);
                    pkgView.setSingleLine(true);
                    pkgView.setEllipsize(TextUtils.TruncateAt.END);
                    textCol.addView(labelView);
                    textCol.addView(pkgView);

                    final CheckBox checkBox = new CheckBox(activity);
                    checkBox.setChecked(selected.contains(entry.packageName));
                    checkBox.setOnCheckedChangeListener((buttonView, isChecked) -> {
                        if (isChecked) {
                            selected.add(entry.packageName);
                        } else {
                            selected.remove(entry.packageName);
                        }
                    });
                    itemRow.setOnClickListener(v -> checkBox.setChecked(!checkBox.isChecked()));

                    itemRow.addView(textCol);
                    itemRow.addView(checkBox);
                    listContainer.addView(itemRow);
                }
            });
        }, "AppLoaderThread").start();

        cancelBtn.setOnClickListener(v -> dialog.dismiss());
        saveBtn.setOnClickListener(v -> {
            UserPreferences.setExcludedApps(activity, selected);
            dialog.dismiss();
            if (onSaved != null) {
                onSaved.run();
            }
        });
        dialog.show();
    }

    private static final class AppEntry implements Comparable<AppEntry> {
        final String label;
        final String packageName;

        AppEntry(String label, String packageName) {
            this.label = label;
            this.packageName = packageName;
        }

        @Override
        public int compareTo(AppEntry other) {
            return label.compareToIgnoreCase(other.label);
        }
    }

    private static List<AppEntry> loadLauncherApps(Context context) {
        PackageManager pm = context.getPackageManager();
        Intent queryIntent = new Intent(Intent.ACTION_MAIN, null);
        queryIntent.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> resolved = pm.queryIntentActivities(queryIntent, 0);

        Set<String> seenPackages = new HashSet<>();
        List<AppEntry> entries = new ArrayList<>();
        String selfPkg = context.getPackageName();

        for (ResolveInfo info : resolved) {
            if (info.activityInfo == null) {
                continue;
            }
            String pkg = info.activityInfo.packageName;
            if (pkg == null || pkg.equals(selfPkg) || !seenPackages.add(pkg)) {
                continue;
            }
            CharSequence rawLabel = info.loadLabel(pm);
            String label = rawLabel != null ? rawLabel.toString() : pkg;
            entries.add(new AppEntry(label, pkg));
        }

        Collections.sort(entries);
        return entries;
    }

    private static AlertDialog buildStyledDialog(Activity activity, View contentView) {
        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setView(contentView)
                .create();
        if (dialog.getWindow() != null) {
            GradientDrawable windowBg = new GradientDrawable();
            windowBg.setColor(COLOR_SURFACE);
            windowBg.setCornerRadius(dp(activity, 20));
            windowBg.setStroke(dp(activity, 1), COLOR_BORDER);
            dialog.getWindow().setBackgroundDrawable(windowBg);
        }
        return dialog;
    }

    private static LinearLayout createDialogRoot(Context context) {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(context, 20);
        root.setPadding(pad, pad, pad, pad);
        return root;
    }

    private static TextView createTitleView(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(COLOR_INK_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.bottomMargin = dp(context, 14);
        tv.setLayoutParams(params);
        return tv;
    }

    private static LinearLayout createActionRow(Context context, String title, TextView subtitleView) {
        LinearLayout row = createRowCard(context);
        row.setOrientation(LinearLayout.VERTICAL);
        row.addView(createRowTitle(context, title));
        row.addView(subtitleView);
        applyTapFeedback(row);
        return row;
    }

    private static LinearLayout createRowCard(Context context) {
        LinearLayout row = new LinearLayout(context);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_ROW_BG);
        bg.setCornerRadius(dp(context, 14));
        bg.setStroke(dp(context, 1), COLOR_DIVIDER);
        row.setBackground(bg);
        row.setPadding(dp(context, 14), dp(context, 12), dp(context, 14), dp(context, 12));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
        );
        params.bottomMargin = dp(context, 10);
        row.setLayoutParams(params);
        return row;
    }

    private static TextView createRowTitle(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(COLOR_INK_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        tv.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return tv;
    }

    private static TextView createRowSubtitle(Context context, String text) {
        TextView tv = new TextView(context);
        tv.setText(text);
        tv.setTextColor(COLOR_INK_SECONDARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        return tv;
    }

    private static TextView createPillTextButton(Context context, String text, int bgColor, int textColor) {
        TextView btn = new TextView(context);
        btn.setText(text);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        btn.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        btn.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(context, 22));
        btn.setBackground(bg);
        btn.setPadding(dp(context, 16), dp(context, 11), dp(context, 16), dp(context, 11));
        applyTapFeedback(btn);
        return btn;
    }

    private static void applyTapFeedback(View view) {
        view.setClickable(true);
        view.setFocusable(true);
        view.setOnTouchListener((v, event) -> {
            switch (event.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    v.setAlpha(0.75f);
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    v.setAlpha(1f);
                    break;
                default:
                    break;
            }
            return false;
        });
    }

    private static String formatCount(int count, String singular, String plural) {
        return count + " " + (count == 1 ? singular : plural);
    }

    private static String formatLastUpdate(Context context) {
        long ts = UserPreferences.getLastListUpdate(context);
        if (ts <= 0L) {
            return "Lista integrada activa · Toca para actualizar";
        }
        String formatted = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
                .format(new Date(ts));
        return "\u00daltima actualizaci\u00f3n: " + formatted;
    }

    private static int dp(Context context, int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                context.getResources().getDisplayMetrics()
        ));
    }
}
