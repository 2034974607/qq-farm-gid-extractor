package app.offline.friendhar;

import android.app.Activity;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.activity.OnBackPressedCallback;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.checkbox.MaterialCheckBox;
import com.google.android.material.color.DynamicColors;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.shape.RelativeCornerSize;
import com.google.android.material.navigation.NavigationBarView;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputLayout;
import com.google.android.material.textfield.TextInputEditText;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Menu;
import android.view.MenuItem;
import android.view.inputmethod.InputMethodManager;
import android.app.Dialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.provider.OpenableColumns;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.InterruptedIOException;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import android.os.Parcelable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Native, offline-only front end. All content resolver I/O and Core work stay off the UI thread. */
public final class MainActivity extends AppCompatActivity {
    private static final int OPEN_HAR = 4101;
    private static final int SAVE_TXT = 4102;
    private static final int NAV_HOME = 201;
    private static final int NAV_HISTORY = 202;
    private static final int NAV_SETTINGS = 203;
    private int NAVY, PANEL, TEXT, MUTED, TEAL, ERROR, OUTLINE, PRIMARY_CONTAINER, ON_PRIMARY_CONTAINER;
    private SharedPreferences preferences;
    private CoordinatorLayout coordinator;
    private FrameLayout destinations;
    private LinearLayout homePage;
    private ScrollView homePageScroll;
    private FrameLayout homeResultsPane;
    private LinearLayout historyPage;
    private LinearLayout settingsPage;
    private BottomNavigationView navigation;
    private TextView toolbarTitle;
    private TextView toolbarSubtitle;
    private MaterialButton toolbarSettings;
    private TextInputLayout inputLayout;
    private TextInputEditText input;
    private MaterialButton extractButton;
    private LinearLayout inputContent;
    private MaterialButton inputToggle;
    private TextView historyStatus;
    private HistoryAdapter historyAdapter;
    private List<HistoryStore.Record> boundHistory;
    private MaterialButton historySelectAllButton;
    private MaterialButton historyDeleteSelectedButton;
    private MaterialButton historyCancelSelectionButton;
    private LinearLayout historySelectionActions;
    private boolean historySelectionMode;
    private final Set<String> selectedHistoryIds = new LinkedHashSet<String>();
    private Snackbar snackbar;
    private static final int MAX_STATE_DRAFT_CHARS = 32768;
    private boolean ready;
    private boolean resumed;
    private AlertDialog historyDialog;
    private static final int ALL_FLOW = Integer.MIN_VALUE;
    private static final String CONTRIBUTOR_SELF = "2034974607";
    private static final String CONTRIBUTOR_AI = "GPT-6.1-Sol";
    private static final String CONTRIBUTOR_SELF_URL = "https://github.com/2034974607";
    private static final String CONTRIBUTOR_AI_URL = "https://github.com/openai";
    private static final String REPOSITORY_URL = "https://github.com/2034974607/qq-farm-gid-extractor";

    private Store store;
    private boolean destroyed;
    private boolean retaining;
    private boolean bindingFilters;
    private boolean bindingFriends;
    private Model boundModel;
    private Filter boundFilter;
    private List<Core.Message> boundMessages;
    private List<Core.Friend> boundFriends;
    private LinearLayout root;
    private TextView status;
    private TextView summary;
    private TextView loginCodeValue;
    private TextView loginCodeHint;
    private LinearLayout loginCodeDetails;
    private MaterialButton copyLoginCodeButton;
    private AlertDialog loginCodeDialog;
    private AlertDialog loginCodeConfirmDialog;
    private AlertDialog shareDialog;
    private AlertDialog sourceCleanupDialog;
    private AlertDialog duplicateImportDialog;
    private View sourceCard;
    private TextView sourceName;
    private TextView importRetention;
    private TextView cleanupHint;
    private MaterialButton deleteSourceButton;
    private final List<java.lang.ref.WeakReference<Dialog>> appDialogs = new ArrayList<>();
    private TextView messageCount;
    private TextView friendCount;
    private TextView friendEmptyTitle;
    private TextView friendEmptyDescription;
    private ProgressBar progress;
    private Button importButton;
    private Button hexButton;
    private Button cancelButton;
    private Button warningsButton;
    private Button exportMessagesButton;
    private Button copyAllButton;
    private Button copy500Button;
    private Button exportIdsButton;
    private Button messagesTab;
    private Button friendsTab;
    private LinearLayout messagePage;
    private LinearLayout friendPage;
    private View friendControls;
    private Spinner connectionSpinner;
    private Spinner flowSpinner;
    private Spinner typeSpinner;
    private Spinner methodSpinner;
    private Spinner separatorSpinner;
    private CheckBox deduplicate;
    private MessageAdapter messageAdapter;
    private FriendAdapter friendAdapter;
    private Dialog detailDialog;
    private TextView detailMetadata;
    private TextView detailText;
    private TextView detailPageLabel;
    private ScrollView detailScroll;
    private Button detailPrevious;
    private Button detailNext;
    private Button detailCopy;
    private Button detailHexCopy;
    private Button detailExport;
    private Button detailTree;
    private Button detailPlain;
    private Button detailHex;

    @Override public void onCreate(Bundle state) {
        preferences = getSharedPreferences("appearance", MODE_PRIVATE);
        int mode = preferences.getInt("theme", 0);
        getDelegate().setLocalNightMode(mode == 1 ? AppCompatDelegate.MODE_NIGHT_NO
                : mode == 2 ? AppCompatDelegate.MODE_NIGHT_YES : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
        super.onCreate(state);
        setScreenshotProtection(preferences.getBoolean("secure_screen", false));
        if (preferences.getBoolean("dynamic", true) && DynamicColors.isDynamicColorAvailable())
            DynamicColors.applyToActivityIfAvailable(this);
        resolvePalette();
        Object previous = getLastCustomNonConfigurationInstance();
        store = previous instanceof Store ? (Store) previous : new Store(getApplicationContext());
        if (!(previous instanceof Store) && state != null) {
            store.tab = state.getInt("tab", 1);
            store.destination = state.getInt("destination", NAV_HOME);
            store.dedup = state.getBoolean("dedup", true);
            store.newline = state.getBoolean("newline", false);
            store.draft = state.getString("draft", "");
            store.inputExpanded = state.getBoolean("inputExpanded", true);
            store.pickerOpen = state.getBoolean("pickerOpen", false);
            store.feedback = state.getBoolean("shareOmitted", false)
                    ? "分享内容未写入系统恢复状态，请重新分享并确认导入。"
                    : state.getBoolean("sensitiveDraftOmitted", false)
                    ? "界面已恢复。非 HEX 草稿可能含登录凭证，未写入恢复状态，请重新导入或粘贴。"
                    : state.getBoolean("draftTooLarge", false)
                    ? "界面已恢复。大段输入和解析数据已被系统回收，请重新粘贴或导入。"
                    : "界面已恢复。若解析数据已被系统回收，请重新导入文件。";
        }
        buildUi();
        ready = true;
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (store.destination != NAV_HOME) { navigate(NAV_HOME); return; }
                if (store.tab == 0) { store.tab = 1; renderTabs(); return; }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
                setEnabled(true);
            }
        });
        store.attach(this);
        render();
        if (store.detailMessage != null) openDetailDialog();
        if (state == null) consumeShareIntent(getIntent());
        else setIntent(new Intent());
    }

    @Override public Object onRetainCustomNonConfigurationInstance() {
        retaining = true;
        store.detach(this);
        return store;
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        out.putInt("tab", store.tab);
        out.putInt("destination", store.destination);
        out.putBoolean("dedup", store.dedup);
        out.putBoolean("newline", store.newline);
        out.putBoolean("inputExpanded", store.inputExpanded);
        out.putBoolean("pickerOpen", store.pickerOpen);
        out.putBoolean("shareOmitted", store.pendingShare != null);
        // HAR drafts may contain login credentials: keep them only in the retained Store.
        boolean draftTooLarge = store.draft.length() > MAX_STATE_DRAFT_CHARS;
        boolean sensitiveDraft = !draftTooLarge && !isRestorableHexDraft(store.draft);
        out.putBoolean("draftTooLarge", draftTooLarge);
        out.putBoolean("sensitiveDraftOmitted", sensitiveDraft);
        if (!draftTooLarge && !sensitiveDraft) out.putString("draft", store.draft);
        super.onSaveInstanceState(out);
    }

    private static boolean isRestorableHexDraft(String value) {
        // Whitelist partial HEX only; JSON (including BOM-prefixed HAR), URLs and other text stay in memory.
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (!(c >= '0' && c <= '9') && !(c >= 'a' && c <= 'f') && !(c >= 'A' && c <= 'F')
                    && c != 'x' && c != 'X' && c != ' ' && c != '\t' && c != '\r' && c != '\n' && c != '\f') return false;
        }
        return true;
    }

    @Override protected void onResume() {
        super.onResume();
        resumed = true;
        render();
        showSharePreview();
    }

    @Override protected void onPause() {
        resumed = false;
        closeLoginCode();
        closeShareDialog(false);
        closeImportDialogs();
        super.onPause();
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        consumeShareIntent(intent);
    }

    private void consumeShareIntent(Intent intent) {
        if (intent == null || !(Intent.ACTION_SEND.equals(intent.getAction())
                || Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction()))) return;
        // Payload is kept only in the retained Store, never in saved-instance state.
        setIntent(new Intent());
        closeLoginCode();
        closeShareDialog(true);
        closeImportDialogs();
        store.pendingDuplicate = null;
        for (java.lang.ref.WeakReference<Dialog> reference : appDialogs) {
            Dialog dialog = reference.get();
            if (dialog != null && dialog.isShowing()) dialog.dismiss();
        }
        store.closeDetail();
        if (store.active != null || store.pickerOpen) {
            store.report("当前有任务或文件选择操作；分享内容未导入，请稍后重新分享。", true);
            return;
        }
        try {
            ArrayList<Uri> uris = new ArrayList<>();
            boolean streamSupplied = intent.hasExtra(Intent.EXTRA_STREAM);
            if (Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())) {
                ArrayList<Parcelable> values = intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
                if (values != null) {
                    if (values.size() > ShareRequest.MAX_FILES) throw new IllegalArgumentException();
                    for (Parcelable value : values) addSharedUri(uris, value);
                }
            } else {
                Parcelable value = intent.getParcelableExtra(Intent.EXTRA_STREAM);
                if (value != null) addSharedUri(uris, value);
            }
            if (uris.isEmpty() && !streamSupplied && intent.getClipData() != null) {
                ClipData clip = intent.getClipData();
                if (clip.getItemCount() > ShareRequest.MAX_FILES) throw new IllegalArgumentException();
                for (int i = 0; i < clip.getItemCount(); i++) {
                    Uri uri = clip.getItemAt(i).getUri();
                    if (uri != null) addSharedUri(uris, uri);
                }
            }
            if (!uris.isEmpty()) {
                store.pendingShare = new ShareRequest(uris);
            } else if (streamSupplied) {
                store.report("分享附件无法读取。请通过系统文件选择器重新选择 HAR。", true);
                return;
            } else {
                CharSequence shared = intent.getCharSequenceExtra(Intent.EXTRA_TEXT);
                if (shared == null && intent.getClipData() != null && intent.getClipData().getItemCount() == 1)
                    shared = intent.getClipData().getItemAt(0).getText();
                if (shared == null || shared.length() == 0) {
                    store.report("没有可导入的 HAR 文件或文本。", true); return;
                }
                if (shared.length() > ImportText.MAX_SHARED_TEXT_CHARS) {
                    store.report("分享文本超过 2097152 字符上限；请分享 HAR 文件或拆分 HEX。", true); return;
                }
                String normalized = ImportText.normalize(shared.toString());
                ImportText.Kind kind = ImportText.classify(normalized);
                if (kind == ImportText.Kind.EMPTY) { store.report("分享文本为空。", true); return; }
                if (kind == ImportText.Kind.URL) {
                    store.report("分享的是链接；请改为分享 HAR 文件或完整 HEX。", true); return;
                }
                store.pendingShare = new ShareRequest(normalized, kind);
            }
            showSharePreview();
        } catch (RuntimeException malformed) {
            store.report("分享内容无法读取。最多接收 16 个系统授权的 content 文件，请重新分享或选择 HAR。", true);
        }
    }

    private static void addSharedUri(List<Uri> uris, Parcelable value) {
        if (!(value instanceof Uri)) throw new IllegalArgumentException();
        Uri uri = ((Uri) value).normalizeScheme();
        if (!"content".equals(uri.getScheme()) || uri.getAuthority() == null || uri.getAuthority().isEmpty())
            throw new IllegalArgumentException();
        if (!uris.contains(uri)) uris.add(uri);
    }

    private void showSharePreview() {
        final ShareRequest request = store.pendingShare;
        if (!resumed || destroyed || request == null || shareDialog != null
                || store.active != null || store.pickerOpen) return;
        closeLoginCode();
        ScrollView scroll = new ScrollView(this);
        LinearLayout content = column();
        content.setPadding(dp(24), dp(8), dp(24), dp(8));
        String description = request.uris.isEmpty()
                ? "收到 " + (request.kind == ImportText.Kind.HAR_JSON ? "HAR JSON" : "待校验 HEX")
                    + " 文本，共 " + request.text.length() + " 字符。"
                : "收到 " + request.uris.size() + " 个附件，将在本机识别 HAR JSON 或 HEX 文本。";
        content.addView(text(description + "\n\n确认后开始提取，并替换当前解析结果。原有历史记录会保留。", 14, TEXT));
        if (request.uris.size() > 1) {
            content.addView(text("按分享顺序选择本次要导入的一个文件：", 13, MUTED));
            android.widget.RadioGroup choices = new android.widget.RadioGroup(this);
            for (int i = 0; i < request.uris.size(); i++) {
                android.widget.RadioButton option = new android.widget.RadioButton(this);
                option.setId(i + 1);
                option.setText("文件 " + (i + 1));
                option.setTextColor(TEXT);
                option.setMinHeight(dp(48));
                choices.addView(option, new LinearLayout.LayoutParams(-1, -2));
            }
            choices.check(request.selected + 1);
            choices.setOnCheckedChangeListener((group, id) -> request.selected = id - 1);
            content.addView(choices);
        }
        content.addView(text("内容可能含登录凭证，确认页仅显示类型和数量。共享 HEX 文件最多 2097152 字符，HAR 文件采用流式读取。", 12, MUTED));
        scroll.setSaveEnabled(false);
        scroll.addView(content);
        AlertDialog dialog = dialogBuilder().setTitle("确认导入分享内容")
                .setView(scroll).setNegativeButton("取消", null).setPositiveButton("开始提取", null).create();
        shareDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (shareDialog == dialog) { shareDialog = null; if (store.pendingShare == request) store.pendingShare = null; }
        });
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (!resumed || store.pendingShare != request || store.active != null || store.pickerOpen) return;
            closeShareDialog(true);
            navigate(NAV_HOME);
            if (!request.uris.isEmpty()) store.importSharedFile(request.uris.get(request.selected));
            else if (request.kind == ImportText.Kind.HAR_JSON) store.importHarText(request.text);
            else store.importHex(request.text);
        }));
        dialog.show();
    }

    private void closeShareDialog(boolean discard) {
        if (shareDialog != null) {
            shareDialog.setOnDismissListener(null);
            shareDialog.dismiss();
            shareDialog = null;
        }
        if (discard && store != null) store.pendingShare = null;
    }

    @Override protected void onDestroy() {
        destroyed = true;
        if (snackbar != null) snackbar.dismiss();
        closeLoginCode();
        closeShareDialog(false);
        closeImportDialogs();
        if (historyDialog != null) {
            historyDialog.setOnDismissListener(null);
            historyDialog.dismiss();
            historyDialog = null;
        }
        if (detailDialog != null) {
            detailDialog.setOnDismissListener(null);
            detailDialog.dismiss();
            detailDialog = null;
        }
        if (store != null) {
            store.detach(this);
            if (!retaining && !isChangingConfigurations()) store.dispose();
        }
        super.onDestroy();
    }

    private void buildUi() {
        coordinator = new CoordinatorLayout(this);
        coordinator.setBackgroundColor(NAVY);
        root = column();
        coordinator.addView(root, new CoordinatorLayout.LayoutParams(-1, -1));
        setContentView(coordinator);
        applyInsets(getWindow(), coordinator);

        LinearLayout toolbar = row();
        toolbar.setPadding(dp(20), dp(8), dp(12), dp(8));
        toolbar.setMinimumHeight(dp(68));
        LinearLayout titles = column();
        toolbarTitle = text("GID 提取", 24, TEXT);
        toolbarTitle.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        toolbarSubtitle = text("离线解析，数据留在本机", 12, MUTED);
        titles.addView(toolbarTitle); titles.addView(toolbarSubtitle);
        toolbar.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        toolbarSettings = iconButton(R.drawable.ic_settings, "打开设置", v -> navigate(NAV_SETTINGS));
        toolbar.addView(toolbarSettings);
        root.addView(toolbar);

        destinations = new FrameLayout(this);
        LinearLayout.LayoutParams destinationParams = new LinearLayout.LayoutParams(-1, 0, 1);
        root.addView(destinations, destinationParams);
        homePage = column();
        homePage.setPadding(dp(16), 0, dp(16), 0);
        homePage.setId(View.generateViewId());
        homePageScroll = new ScrollView(this);
        homePageScroll.setFillViewport(false);
        homePageScroll.setVerticalScrollBarEnabled(true);
        homePageScroll.setClipToPadding(false);
        LinearLayout pageContent = column();
        LinearLayout homeHeader = column();
        homeHeader.addView(buildInputArea(), new LinearLayout.LayoutParams(-1, -2));
        homeHeader.addView(buildLoginCodeCard(), new LinearLayout.LayoutParams(-1, -2));
        homeHeader.addView(buildSourceCard(), new LinearLayout.LayoutParams(-1, -2));

        LinearLayout resultHeading = row();
        summary = text("准备开始", 18, TEXT);
        summary.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        summary.setPadding(dp(4), dp(12), 0, dp(8));
        summary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        resultHeading.addView(summary, new LinearLayout.LayoutParams(0, -2, 1));
        warningsButton = button("提示", v -> showWarnings());
        resultHeading.addView(warningsButton);
        resultHeading.addView(iconButton(R.drawable.ic_more_horiz, "解析统计与清空结果", v -> showResultMenu()));
        homeHeader.addView(resultHeading);
        pageContent.addView(homeHeader, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout tabs = row();
        tabs.setPadding(0, 0, 0, dp(4));
        friendsTab = button("GID 结果", v -> { store.tab = 1; renderTabs(); });
        messagesTab = button("详细报文", v -> { store.tab = 0; renderTabs(); });
        addEqual(tabs, friendsTab); addEqual(tabs, messagesTab);
        pageContent.addView(tabs);
        FrameLayout content = new FrameLayout(this);
        homeResultsPane = content;
        pageContent.addView(content, new LinearLayout.LayoutParams(-1, dp(1)));
        homePageScroll.addView(pageContent, new ScrollView.LayoutParams(-1, -2));
        homePage.addView(homePageScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        homePageScroll.addOnLayoutChangeListener((view, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> fitHomeResultsToViewport());
        messagePage = buildMessagePage();
        friendPage = buildFriendPage();
        content.addView(messagePage, new FrameLayout.LayoutParams(-1, -1));
        content.addView(friendPage, new FrameLayout.LayoutParams(-1, -1));
        destinations.addView(homePage, new FrameLayout.LayoutParams(-1, -1));
        historyPage = buildHistoryPage();
        settingsPage = buildSettingsPage();
        destinations.addView(historyPage, new FrameLayout.LayoutParams(-1, -1));
        destinations.addView(settingsPage, new FrameLayout.LayoutParams(-1, -1));

        navigation = new BottomNavigationView(this);
        navigation.setBackgroundColor(PANEL);
        navigation.setElevation(0);
        navigation.setLabelVisibilityMode(NavigationBarView.LABEL_VISIBILITY_LABELED);
        Menu menu = navigation.getMenu();
        menu.add(Menu.NONE, NAV_HOME, Menu.NONE, "提取").setIcon(R.drawable.ic_home);
        menu.add(Menu.NONE, NAV_HISTORY, Menu.NONE, "历史").setIcon(R.drawable.ic_history);
        menu.add(Menu.NONE, NAV_SETTINGS, Menu.NONE, "设置").setIcon(R.drawable.ic_settings);
        navigation.setOnItemSelectedListener(item -> { navigate(item.getItemId()); return true; });
        navigation.setOnItemReselectedListener(item -> {
            if (item.getItemId() == NAV_HISTORY) store.refreshHistory();
        });
        root.addView(navigation, new LinearLayout.LayoutParams(-1, -2));
        renderNavigation();
    }

    private void fitHomeResultsToViewport() {
        if (homePageScroll == null || homeResultsPane == null) return;
        int height = homePageScroll.getHeight();
        if (height <= 0) return;
        ViewGroup.LayoutParams params = homeResultsPane.getLayoutParams();
        if (params.height != height) {
            params.height = height;
            homeResultsPane.setLayoutParams(params);
        }
    }

    private void relayPageScroll(float deltaY) {
        if (homePageScroll != null) homePageScroll.scrollBy(0, Math.round(deltaY));
    }

    private View buildInputArea() {
        LinearLayout area = column();
        inputToggle = button("输入内容", v -> {
            store.inputExpanded = !store.inputExpanded;
            renderInputExpansion();
        });
        inputToggle.setText(store.inputExpanded ? "收起输入" : "输入新内容");
        inputToggle.setVisibility(store.model == null ? View.GONE : View.VISIBLE);
        area.addView(inputToggle, new LinearLayout.LayoutParams(-1, -2));
        inputContent = column();
        LinearLayout composer = column();
        composer.setPadding(dp(12), dp(8), dp(12), dp(8));
        inputLayout = new TextInputLayout(this);
        inputLayout.setHint("粘贴完整 HEX");
        inputLayout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        inputLayout.setBoxCornerRadii(dp(12), dp(12), dp(12), dp(12));
        inputLayout.setStartIconDrawable(R.drawable.ic_content_paste);
        inputLayout.setStartIconContentDescription("从剪贴板粘贴");
        inputLayout.setStartIconOnClickListener(v -> pasteInput());
        inputLayout.setEndIconMode(TextInputLayout.END_ICON_CLEAR_TEXT);
        inputLayout.setEndIconContentDescription("清空输入");
        input = new TextInputEditText(inputLayout.getContext());
        input.setTextSize(15);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(2); input.setMaxLines(4);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        input.setSaveEnabled(false);
        input.setText(store.draft);
        inputLayout.addView(input, new LinearLayout.LayoutParams(-1, -2));
        inputLayout.setHelperText("支持完整 HEX 或 HAR JSON；HAR 文件请直接导入");
        composer.addView(inputLayout, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout actions = row();
        importButton = button("导入 HAR", v -> chooseHar());
        ((MaterialButton) importButton).setIconResource(R.drawable.ic_upload_file);
        extractButton = filledButton("开始提取", v -> extractInput());
        extractButton.setIconResource(R.drawable.ic_play_arrow);
        addEqual(actions, importButton); addEqual(actions, extractButton);
        composer.addView(actions);
        // Existing manual HEX entry remains available through the shared input area.
        hexButton = extractButton;
        MaterialCardView card = card(composer);
        inputContent.addView(card, new LinearLayout.LayoutParams(-1, -2));
        area.addView(inputContent);
        input.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                store.draft = s.toString();
                inputLayout.setError(null);
                if (ready) updateInputState();
            }
            @Override public void afterTextChanged(Editable value) { }
        });
        LinearLayout stateLine = row();
        status = text("", 12, MUTED);
        status.setPadding(dp(4), dp(6), dp(4), dp(6));
        status.setMaxLines(3);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        stateLine.addView(status, new LinearLayout.LayoutParams(0, -2, 1));
        cancelButton = button("取消", v -> store.cancelWork());
        stateLine.addView(cancelButton);
        area.addView(stateLine);
        progress = new com.google.android.material.progressindicator.LinearProgressIndicator(this);
        progress.setIndeterminate(true);
        area.addView(progress, new LinearLayout.LayoutParams(-1, dp(4)));
        return area;
    }

    private View buildLoginCodeCard() {
        LinearLayout content = column();
        content.setPadding(dp(12), dp(8), dp(8), dp(8));
        LinearLayout line = row();
        loginCodeDetails = column();
        loginCodeDetails.setMinimumHeight(dp(48));
        loginCodeDetails.setGravity(Gravity.CENTER_VERTICAL);
        loginCodeDetails.setPadding(dp(4), 0, dp(8), 0);
        TextView title = text("最新 WSS 登录 code", 14, TEXT);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        loginCodeDetails.addView(title);
        loginCodeValue = text("导入 HAR 后显示", 14, MUTED);
        loginCodeValue.setTypeface(Typeface.MONOSPACE);
        loginCodeValue.setMaxLines(1);
        loginCodeValue.setEllipsize(android.text.TextUtils.TruncateAt.END);
        loginCodeValue.setSaveEnabled(false);
        loginCodeValue.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        loginCodeDetails.addView(loginCodeValue);
        loginCodeDetails.setOnClickListener(v -> showLoginCode());
        loginCodeDetails.setFocusable(true);
        android.util.TypedValue ripple = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, ripple, true);
        loginCodeDetails.setBackgroundResource(ripple.resourceId);
        line.addView(loginCodeDetails, new LinearLayout.LayoutParams(0, -2, 1));
        copyLoginCodeButton = iconButton(R.drawable.ic_content_copy, "确认后复制完整登录 code", v -> requestCopyLoginCode(store.model));
        line.addView(copyLoginCodeButton);
        content.addView(line);
        loginCodeHint = text("", 12, MUTED);
        loginCodeHint.setPadding(dp(4), dp(2), dp(4), 0);
        content.addView(loginCodeHint);
        return card(content);
    }

    private View buildSourceCard() {
        LinearLayout content = column();
        content.setPadding(dp(12), dp(8), dp(12), dp(8));
        sourceName = text("", 13, TEXT);
        sourceName.setSaveEnabled(false);
        content.addView(sourceName);
        importRetention = text("", 12, MUTED);
        importRetention.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(importRetention);
        cleanupHint = text("", 12, MUTED);
        content.addView(cleanupHint);
        deleteSourceButton = button("删除本次源文件…", v -> confirmSourceCleanup(store.model));
        deleteSourceButton.setIconResource(R.drawable.ic_delete);
        content.addView(deleteSourceButton, new LinearLayout.LayoutParams(-1, -2));
        sourceCard = card(content);
        return sourceCard;
    }

    private void renderSourceCard() {
        Model model = store.model;
        sourceCard.setVisibility(model == null ? View.GONE : View.VISIBLE);
        if (model == null) return;
        ImportStatus state = model.importStatus;
        SourceFile file = model.sourceFile;
        sourceName.setText(file == null ? "本次结果 · " + (model.harSource ? "HAR 文本" : "HEX 文本") : "源文件：" + file.name);
        importRetention.setText(store.historyMutations > 0 ? "正在更新历史记录，完成后再确认源文件清理。" : state.historySummary());
        importRetention.setTextColor(state.history == ImportStatus.History.FAILED
                || state.history == ImportStatus.History.REMOVED || state.history == ImportStatus.History.UNVERIFIED ? ERROR : MUTED);
        String hint = file == null ? "历史只保存 GID；code 和原始报文仅留在当前结果中。" : file.cleanupMessage;
        if (file != null && hint.isEmpty()) {
            if (!state.useful()) hint = "未提取到 GID 或可用 code，保留源文件以便检查。";
            else if (state.cleanup == ImportStatus.Cleanup.UNSUPPORTED) hint = "文件来源未提供删除支持或写入授权，请到文件管理器清理。";
            else hint = "可先复制或导出，再确认删除；code 和原始报文不会写入历史。";
        }
        cleanupHint.setText(hint);
        deleteSourceButton.setVisibility(file != null && state.useful() ? View.VISIBLE : View.GONE);
        deleteSourceButton.setText(state.cleanup == ImportStatus.Cleanup.DELETED ? "源文件已删除"
                : state.cleanup == ImportStatus.Cleanup.DELETING ? "正在核对并删除源文件…"
                : state.cleanup == ImportStatus.Cleanup.UNCONFIRMED ? "请到文件管理器核对删除结果"
                : state.cleanup == ImportStatus.Cleanup.CHANGED ? "源文件已变化，请重新导入"
                : state.cleanup == ImportStatus.Cleanup.UNSUPPORTED ? "此来源不允许应用删除" : "删除本次源文件…");
        deleteSourceButton.setEnabled(state.canDelete() && store.active == null && !store.pickerOpen
                && store.pendingDuplicate == null && store.pendingShare == null && store.historyMutations == 0);
    }

    private void confirmSourceCleanup(final Model expected) {
        if (!resumed || destroyed || expected == null || store.model != expected || expected.sourceFile == null
                || !expected.importStatus.useful() || expected.importStatus.history == ImportStatus.History.PENDING
                || store.active != null || store.pickerOpen || store.pendingShare != null
                || store.pendingDuplicate != null || store.historyMutations > 0 || sourceCleanupDialog != null) return;
        final ImportStatus state = expected.importStatus;
        final SourceFile expectedFile = expected.sourceFile;
        final ImportStatus.History confirmedHistory = state.history;
        final String confirmedRecord = state.historyId;
        if (state.cleanup != ImportStatus.Cleanup.AVAILABLE && state.cleanup != ImportStatus.Cleanup.UNSUPPORTED) return;
        closeLoginCode();
        String message = "文件：" + expected.sourceFile.name + "\n\n" + state.resultSummary()
                + "\n\n" + state.retentionWarning() + "\n\n"
                + (state.canDelete() ? "只删除上面这一个源文件，操作无法撤销。"
                : "该文件来源未提供删除支持或写入授权，本应用未执行删除，请到文件管理器清理。");
        TextView explanation = text(message, 14, TEXT);
        explanation.setPadding(dp(24), dp(8), dp(24), dp(8));
        explanation.setSaveEnabled(false);
        ScrollView scroll = new ScrollView(this);
        scroll.setSaveEnabled(false);
        scroll.addView(explanation, new ScrollView.LayoutParams(-1, -2));
        MaterialAlertDialogBuilder builder = dialogBuilder().setTitle(state.canDelete() ? "删除本次源文件？" : "源文件已保留")
                .setView(scroll).setNegativeButton("保留", null);
        if (state.canDelete()) builder.setPositiveButton("删除此文件", null);
        final AlertDialog dialog = builder.create();
        sourceCleanupDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (sourceCleanupDialog == dialog) { sourceCleanupDialog = null; state.promptPending = false; }
        });
        dialog.setOnShowListener(d -> {
            if (dialog.getButton(AlertDialog.BUTTON_POSITIVE) == null) return;
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                boolean valid = resumed && store.model == expected && expected.sourceFile == expectedFile
                        && store.active == null && !store.pickerOpen && state.history == confirmedHistory
                        && java.util.Objects.equals(state.historyId, confirmedRecord)
                        && store.pendingShare == null && store.pendingDuplicate == null && store.historyMutations == 0 && state.canDelete();
                dialog.dismiss();
                if (valid) store.deleteSource(expected);
                else notice("本次文件、历史保存状态或任务状态已变化，请重新确认");
            });
        });
        dialog.show();
    }

    private void showPendingImportDialogs() {
        if (!resumed || destroyed || store.active != null || store.pickerOpen || store.pendingShare != null
                || store.historyMutations > 0 || shareDialog != null || sourceCleanupDialog != null || duplicateImportDialog != null) return;
        if (store.pendingDuplicate != null) { showDuplicateImport(); return; }
        Model model = store.model;
        if (store.destination == NAV_HOME && model != null && model.importStatus.shouldPrompt()
                && loginCodeDialog == null && loginCodeConfirmDialog == null && detailDialog == null && historyDialog == null)
            confirmSourceCleanup(model);
    }

    private void showDuplicateImport() {
        final DuplicateImport request = store.pendingDuplicate;
        if (request == null) return;
        final Model current = store.model;
        final boolean sameCurrent = current != null && current.sourceFile != null
                && ImportFingerprint.same(current.sourceFile.fingerprint, request.file.fingerprint);
        final HistoryStore.Record previous = store.duplicateHistory(request.file);
        String description = "文件：" + request.file.name + "\n\n这份内容在本次使用中已处理过。按完整文件内容识别，不按文件名判断。\n\n"
                + (sameCurrent ? "当前显示的就是同一内容的结果，可直接查看。"
                : previous != null ? "可以查看之前保存的 GID；原始报文和 code 需要重新导入。"
                : "之前的完整结果已不在当前页面，需重新导入才能查看；未保存的 code 和报文不会恢复。");
        MaterialAlertDialogBuilder builder = dialogBuilder().setTitle("这份文件刚处理过")
                .setMessage(description).setNegativeButton("取消", null).setPositiveButton("仍然导入", null);
        if (sameCurrent || previous != null) builder.setNeutralButton(sameCurrent ? "查看当前结果" : "查看历史 GID", null);
        final AlertDialog dialog = builder.create();
        duplicateImportDialog = dialog;
        dialog.setOnDismissListener(d -> {
            if (duplicateImportDialog == dialog) {
                duplicateImportDialog = null;
                if (store.pendingDuplicate == request) store.pendingDuplicate = null;
                render();
            }
        });
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                boolean valid = resumed && store.pendingDuplicate == request && store.active == null && !store.pickerOpen;
                // Clear this request before dismissing, so it cannot reappear during a render.
                store.pendingDuplicate = null;
                dialog.dismiss();
                if (valid) store.importFile(request.file.uri, request.shared, request.file.fingerprint);
            });
            if (dialog.getButton(AlertDialog.BUTTON_NEUTRAL) != null)
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                    if (!resumed || store.pendingDuplicate != request || store.active != null || store.pickerOpen) return;
                    store.pendingDuplicate = null;
                    if (sameCurrent && store.model == current) {
                        // Associate the just-selected copy with the identical current result.
                        SourceFile prior = current.sourceFile;
                        boolean unresolvedSameSource = prior.uri.equals(request.file.uri)
                                && (current.importStatus.cleanup == ImportStatus.Cleanup.UNCONFIRMED
                                    || current.importStatus.cleanup == ImportStatus.Cleanup.DELETED);
                        if (!unresolvedSameSource) {
                            current.sourceFile = request.file;
                            current.importStatus.cleanup = request.file.deleteSupported
                                    ? ImportStatus.Cleanup.AVAILABLE : ImportStatus.Cleanup.UNSUPPORTED;
                        }
                        current.importStatus.promptPending = false;
                        navigate(NAV_HOME);
                    }
                    dialog.dismiss();
                    if (!sameCurrent && previous != null) { navigate(NAV_HISTORY); showHistory(previous); }
                });
        });
        dialog.show();
    }

    private void closeImportDialogs() {
        if (sourceCleanupDialog != null) {
            sourceCleanupDialog.setOnDismissListener(null);
            sourceCleanupDialog.dismiss();
            sourceCleanupDialog = null;
        }
        if (duplicateImportDialog != null) {
            duplicateImportDialog.setOnDismissListener(null);
            duplicateImportDialog.dismiss();
            duplicateImportDialog = null;
        }
    }

    private void renderLoginCode() {
        Model model = store.model;
        Core.Result result = model == null ? null : model.result;
        boolean available = result != null && !result.latestWssCode.isEmpty();
        boolean busy = store.active != null || store.pickerOpen;
        String value = available ? SecurityDisplay.maskedCode(result.latestWssCode) : model == null ? "导入 HAR 后显示"
                : !model.harSource ? "HEX 不含 WSS 请求地址" : result.latestWssEntryIndex < 0
                ? "未找到 WSS 连接" : "最新连接未含可用 code";
        loginCodeValue.setText(value);
        loginCodeValue.setTextColor(available ? TEXT : MUTED);
        loginCodeDetails.setEnabled(available && !busy);
        loginCodeDetails.setContentDescription(available ? "最新 WSS 登录 code 已隐藏，点按查看保护选项"
                : "最新 WSS 登录 code，" + loginCodeValue.getText());
        copyLoginCodeButton.setEnabled(available && !busy);
        loginCodeHint.setVisibility(result != null && result.latestWssEntryIndex >= 0 ? View.VISIBLE : View.GONE);
        if (result != null && result.latestWssEntryIndex >= 0) {
            loginCodeHint.setText("连接 " + result.latestWssConnection
                    + (result.latestWssTimeOrdered ? " · 按连接时间" : " · 时间不全，按文件顺序")
                    + (available ? " · 默认隐藏，点按查看\n登录凭证请勿分享" : "\n不使用较早连接的旧凭证"));
        }
    }

    private void showLoginCode() {
        final Model expectedModel = store.model;
        if (!resumed || store.active != null || store.pickerOpen || expectedModel == null
                || expectedModel.result.latestWssCode.isEmpty()) return;
        closeLoginCode();
        ScrollView scroll = new ScrollView(this);
        final TextView value = text(SecurityDisplay.maskedCode(expectedModel.result.latestWssCode), 16, TEXT);
        value.setTypeface(Typeface.MONOSPACE);
        value.setPadding(dp(24), dp(12), dp(24), dp(16));
        value.setContentDescription("登录 code 已隐藏");
        value.setSaveEnabled(false);
        value.setTextIsSelectable(false);
        scroll.setSaveEnabled(false);
        scroll.addView(value, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = dialogBuilder().setTitle("WSS 登录 code（敏感凭证）")
                .setView(scroll).setNegativeButton("关闭", null)
                .setNeutralButton("显示完整", null).setPositiveButton("复制…", null).create();
        loginCodeDialog = dialog;
        dialog.setOnDismissListener(d -> { if (loginCodeDialog == dialog) loginCodeDialog = null; });
        final boolean[] showing = {false};
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                if (!resumed || store.model != expectedModel || store.active != null || store.pickerOpen) {
                    closeLoginCode(); return;
                }
                showing[0] = !showing[0];
                value.setText(showing[0] ? expectedModel.result.latestWssCode
                        : SecurityDisplay.maskedCode(expectedModel.result.latestWssCode));
                value.setContentDescription(showing[0] ? null : "登录 code 已隐藏");
                dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setText(showing[0] ? "重新隐藏" : "显示完整");
            });
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> requestCopyLoginCode(expectedModel));
        });
        dialog.show();
    }

    private void requestCopyLoginCode(final Model expectedModel) {
        if (!resumed || expectedModel == null || store.model != expectedModel || store.active != null || store.pickerOpen
                || expectedModel.result.latestWssCode.isEmpty()) {
            closeLoginCode();
            return;
        }
        if (loginCodeConfirmDialog != null) return;
        final AlertDialog confirm = dialogBuilder()
                .setTitle("确认复制登录凭证？")
                .setMessage("完整 WSS code 将放入系统剪贴板。请勿粘贴到他人可见的位置。")
                .setNegativeButton("取消", null).setPositiveButton("复制完整 code", null).create();
        loginCodeConfirmDialog = confirm;
        confirm.setOnDismissListener(d -> { if (loginCodeConfirmDialog == confirm) loginCodeConfirmDialog = null; });
        confirm.setOnShowListener(d -> confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            boolean valid = resumed && store.model == expectedModel && store.active == null && !store.pickerOpen
                    && !expectedModel.result.latestWssCode.isEmpty();
            confirm.dismiss();
            closeLoginCode();
            if (!valid) { notice("解析内容已变化，请重新选择要复制的登录凭证"); return; }
            boolean autoClear = preferences.getBoolean("clear_sensitive_clipboard", false);
            if (store.copySensitiveCode(expectedModel.result.latestWssCode, autoClear))
                notice(autoClear ? "登录 code 已复制；若剪贴板未被替换，将在 60 秒后尝试清除" : "登录 code 已完整复制");
            else notice("复制未完成，请检查系统剪贴板后重试");
        }));
        confirm.show();
    }

    private void closeLoginCode() {
        if (loginCodeConfirmDialog != null) {
            loginCodeConfirmDialog.setOnDismissListener(null);
            loginCodeConfirmDialog.dismiss();
            loginCodeConfirmDialog = null;
        }
        if (loginCodeDialog != null) {
            loginCodeDialog.setOnDismissListener(null);
            loginCodeDialog.dismiss();
            loginCodeDialog = null;
        }
    }

    private void setScreenshotProtection(boolean enabled) {
        protectWindow(getWindow(), enabled);
        for (int i = appDialogs.size() - 1; i >= 0; i--) {
            Dialog dialog = appDialogs.get(i).get();
            if (dialog == null) appDialogs.remove(i);
            else protectWindow(dialog.getWindow(), enabled);
        }
    }

    private void protectWindow(Window window, boolean enabled) {
        if (window == null) return;
        if (enabled) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
    }

    private void protectDialog(Dialog dialog) {
        protectWindow(dialog.getWindow(), preferences.getBoolean("secure_screen", false));
        for (int i = appDialogs.size() - 1; i >= 0; i--)
            if (appDialogs.get(i).get() == null) appDialogs.remove(i);
        appDialogs.add(new java.lang.ref.WeakReference<>(dialog));
    }

    private MaterialAlertDialogBuilder dialogBuilder() {
        return new MaterialAlertDialogBuilder(this) {
            @Override public AlertDialog create() {
                AlertDialog dialog = super.create();
                protectDialog(dialog); // Set FLAG_SECURE before the first displayed frame.
                return dialog;
            }
        };
    }

    private void renderInputExpansion() {
        if (store.model == null) store.inputExpanded = true;
        inputContent.setVisibility(store.inputExpanded ? View.VISIBLE : View.GONE);
        inputToggle.setVisibility(store.model == null ? View.GONE : View.VISIBLE);
        inputToggle.setText(store.inputExpanded ? "收起输入" : "输入新内容");
        if (!store.inputExpanded) hideKeyboard();
    }

    private void hideKeyboard() {
        InputMethodManager keyboard = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (keyboard != null) keyboard.hideSoftInputFromWindow(input.getWindowToken(), 0);
        input.clearFocus();
    }

    private void pasteInput() {
        if (store.active != null || store.pickerOpen) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        ClipData clip = clipboard == null ? null : clipboard.getPrimaryClip();
        CharSequence value = clip == null || clip.getItemCount() == 0 ? null : clip.getItemAt(0).coerceToText(this);
        if (value == null || value.length() == 0) { notice("剪贴板没有可粘贴的文本"); return; }
        if (value.length() > 2 * 1024 * 1024) { notice("粘贴内容过大，请通过文件导入 HAR；大 HEX 可从解析操作中手动输入"); return; }
        input.setText(value);
        input.setSelection(input.length());
        notice("已粘贴，请确认后开始提取");
    }

    private void updateInputState() {
        if (extractButton == null) return;
        boolean busy = store.active != null || store.pickerOpen;
        extractButton.setEnabled(!busy && !store.draft.trim().isEmpty());
        input.setEnabled(!busy);
        inputLayout.setEnabled(!busy);
        String value = ImportText.normalize(store.draft);
        ImportText.Kind kind = ImportText.classify(value);
        inputLayout.setHelperText(kind == ImportText.Kind.HAR_JSON ? "已识别为 HAR JSON，将在本机解析"
                : kind == ImportText.Kind.EMPTY ? "支持完整 HEX 或 HAR JSON；HAR 文件请直接导入"
                : kind == ImportText.Kind.URL ? "链接不会联网打开；请导入 HAR 或粘贴完整 HEX"
                : "将按完整 HEX 解析；不把普通数字猜测为 GID");
    }

    private void extractInput() {
        if (store.active != null || store.pickerOpen) return;
        String value = ImportText.normalize(store.draft);
        ImportText.Kind kind = ImportText.classify(value);
        if (kind == ImportText.Kind.EMPTY) { inputLayout.setError("请先粘贴完整 HEX 或 HAR JSON"); return; }
        if (kind == ImportText.Kind.URL) {
            inputLayout.setError("当前工具不联网读取链接，请导入 HAR 文件或完整 HEX"); return;
        }
        hideKeyboard();
        if (kind == ImportText.Kind.HAR_JSON) store.importHarText(value); else store.importHex(value);
    }

    private LinearLayout buildHistoryPage() {
        LinearLayout page = column();
        page.setPadding(dp(16), 0, dp(16), 0);
        historyStatus = text("正在读取本地历史…", 13, MUTED);
        historyStatus.setPadding(dp(4), dp(8), dp(4), dp(16));
        page.addView(historyStatus);
        historySelectionActions = row();
        historySelectAllButton = button("全选", v -> toggleSelectAllHistory());
        historyDeleteSelectedButton = filledButton("删除选中", v -> confirmDeleteSelectedHistory());
        historyCancelSelectionButton = iconButton(R.drawable.ic_close, "退出勾选模式", v -> cancelHistorySelectionMode());
        historySelectionActions.addView(historySelectAllButton, new LinearLayout.LayoutParams(0, -2, 1));
        historySelectionActions.addView(historyDeleteSelectedButton, new LinearLayout.LayoutParams(0, -2, 1));
        historySelectionActions.addView(historyCancelSelectionButton);
        historySelectionActions.setVisibility(View.GONE);
        page.addView(historySelectionActions, new LinearLayout.LayoutParams(-1, -2));
        FrameLayout content = new FrameLayout(this);
        page.addView(content, new LinearLayout.LayoutParams(-1, 0, 1));
        ListView list = new ListView(this);
        list.setDivider(null);
        list.setDividerHeight(dp(8));
        list.setClipToPadding(false);
        list.setPadding(0, 0, 0, dp(12));
        historyAdapter = new HistoryAdapter();
        list.setAdapter(historyAdapter);
        LinearLayout empty = emptyState(R.drawable.ic_history, "还没有提取记录", "成功提取 GID 后会自动保存在本机\n不保存原始 HAR、链接或报文");
        content.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        content.addView(list, new FrameLayout.LayoutParams(-1, -1));
        list.setEmptyView(empty);
        return page;
    }

    private LinearLayout buildSettingsPage() {
        LinearLayout page = column();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout content = column();
        content.setPadding(dp(16), dp(8), dp(16), dp(24));
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        page.addView(scroll, new LinearLayout.LayoutParams(-1, -1));
        sectionLabel(content, "外观");
        LinearLayout appearance = column();
        String[] themes = {"跟随系统", "浅色", "深色"};
        int mode = Math.max(0, Math.min(2, preferences.getInt("theme", 0)));
        appearance.addView(settingRow(R.drawable.ic_dark_mode, "主题", themes[mode], v -> chooseTheme()));
        if (DynamicColors.isDynamicColorAvailable()) {
            LinearLayout dynamic = row();
            dynamic.setPadding(dp(16), dp(4), dp(16), dp(4));
            LinearLayout label = column();
            label.addView(text("动态取色", 16, TEXT));
            label.addView(text("使用系统壁纸配色", 13, MUTED));
            dynamic.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
            MaterialSwitch toggle = new MaterialSwitch(this);
            toggle.setContentDescription("动态取色，使用系统壁纸配色");
            toggle.setMinHeight(dp(56));
            toggle.setChecked(preferences.getBoolean("dynamic", true));
            toggle.setOnCheckedChangeListener((button, checked) -> {
                preferences.edit().putBoolean("dynamic", checked).apply();
                recreate();
            });
            dynamic.addView(toggle);
            appearance.addView(dynamic);
        }
        addCard(content, appearance);
        sectionLabel(content, "数据与隐私");
        LinearLayout data = column();
        data.addView(settingRow(R.drawable.ic_delete, "清理历史记录", "仅清理本机保存的 GID 历史", v -> confirmClearHistory()));
        data.addView(settingSwitch("阻止截屏", "尽力隐藏应用画面和登录 code 弹窗的截图及最近任务预览", "secure_screen", false,
                (button, enabled) -> { preferences.edit().putBoolean("secure_screen", enabled).apply(); setScreenshotProtection(enabled); }));
        data.addView(settingSwitch("自动清除敏感剪贴板", "复制登录 code 后 60 秒尝试清除；若剪贴板已被替换则不清除", "clear_sensitive_clipboard", false,
                (button, enabled) -> {
                    preferences.edit().putBoolean("clear_sensitive_clipboard", enabled).apply();
                    if (!enabled) store.cancelSensitiveClipboardClear();
                }));
        data.addView(settingRow(R.drawable.ic_shield, "离线与数据说明", "无网络权限，不上传抓包和提取结果", v -> showSelectable("离线与数据", "HAR、HEX 和 GID 提取均在设备本机完成。应用不声明网络或存储权限，不含广告、统计或云端接口。\n\n历史记录只保存提取时间、HAR / HEX 类型及去重 GID；不保存原始报文、请求地址、昵称和凭据。最多保存 20 次记录及 8 MiB，达到限额时移除最旧的完整记录。清理历史不影响当前解析结果或已导出的文件。\n\n首页仅显示固定掩码；查看完整 WSS 登录 code 前须主动点按，复制前再次确认。code 仅保留于当前解析模型，不写入历史或恢复状态，HAR 输入草稿也不写入恢复状态。\n\n登录 code 是游戏登录凭证，请勿分享。复制时仅复制完整 code，并标记为敏感剪贴板内容；可选的自动清除仅在 60 秒后检查剪贴板标签和内容指纹仍匹配时尝试清除，应用关闭、系统限制及进程终止可能影响结果。阻止截屏设置尽力保护本应用窗口，不改变输入数据或清除内存。主动导出的 TXT 可能包含个人数据，请妥善保管。GID 不代表已经确认的 QQ 号。\n\n点击设置页的 GitHub 仓库入口或贡献人员条目时，将对应的固定 GitHub 地址交给外部浏览器或应用打开，不附带 HAR、HEX、GID 或历史记录。")));
        addCard(content, data);
        sectionLabel(content, "应用");
        LinearLayout about = column();
        about.addView(settingRow(R.drawable.ic_info, "应用版本", appVersion(), v -> showAbout()));
        about.addView(settingRow(R.drawable.ic_history, "更新日志", "查看本版与历史版本的改动", v -> showChangelog()));
        about.addView(settingRow(R.drawable.ic_code, "关于 GID 提取", "使用说明与开源许可", v -> showAbout()));
        about.addView(settingRow(R.drawable.ic_info, "贡献人员", CONTRIBUTOR_SELF + "、OpenAI（" + CONTRIBUTOR_AI + "）", v -> showContributors()));
        about.addView(settingRow(R.drawable.ic_github, "GitHub 仓库", "github.com/2034974607/qq-farm-gid-extractor\n在外部浏览器或应用中打开", v -> openGitHub("GitHub 仓库", REPOSITORY_URL)));
        addCard(content, about);
        TextView footnote = text("本机处理 · 无广告 · 无网络权限", 12, MUTED);
        footnote.setGravity(Gravity.CENTER);
        footnote.setPadding(0, dp(24), 0, 0);
        content.addView(footnote);
        return page;
    }

    private void chooseTheme() {
        final String[] modes = {"跟随系统", "浅色", "深色"};
        int selected = Math.max(0, Math.min(2, preferences.getInt("theme", 0)));
        dialogBuilder().setTitle("主题")
                .setSingleChoiceItems(modes, selected, (dialog, which) -> {
                    dialog.dismiss();
                    if (which == preferences.getInt("theme", 0)) return;
                    preferences.edit().putInt("theme", which).apply();
                    recreate();
                }).setNegativeButton("取消", null).show();
    }

    private String appVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (android.content.pm.PackageManager.NameNotFoundException ignored) { return "未知版本"; }
    }

    private void showContributors() {
        LinearLayout content = column();
        content.setPadding(dp(8), 0, dp(8), dp(8));
        content.addView(contributorRow(R.drawable.avatar_2034974607, CONTRIBUTOR_SELF,
                "项目贡献", "@2034974607",
                v -> openGitHub(CONTRIBUTOR_SELF + " 的 GitHub 主页", CONTRIBUTOR_SELF_URL)));
        content.addView(contributorRow(R.drawable.avatar_openai, "OpenAI",
                CONTRIBUTOR_AI + " · AI 辅助开发", "@openai",
                v -> openGitHub("OpenAI 的 GitHub 主页", CONTRIBUTOR_AI_URL)));
        TextView hint = text("点击条目，在外部浏览器或应用中打开 GitHub 主页", 12, MUTED);
        hint.setPadding(dp(16), dp(8), dp(16), dp(8));
        content.addView(hint);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content, new ScrollView.LayoutParams(-1, -2));
        dialogBuilder().setTitle("贡献人员")
                .setView(scroll).setPositiveButton("关闭", null).show();
    }

    private View contributorRow(int avatar, String name, String role, String handle,
            View.OnClickListener action) {
        LinearLayout item = row();
        item.setPadding(dp(16), dp(16), dp(16), dp(16));
        item.setMinimumHeight(dp(88));

        TextView title = text(name, 16, TEXT);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        // Roughly 2.5 title lines; cap growth to leave room for text on narrow screens.
        int diameter = Math.max(dp(48), Math.min(dp(80), Math.round(title.getLineHeight() * 2.5f)));
        ShapeableImageView portrait = new ShapeableImageView(this);
        portrait.setShapeAppearanceModel(portrait.getShapeAppearanceModel().toBuilder()
                .setAllCornerSizes(new RelativeCornerSize(.5f)).build());
        portrait.setScaleType(android.widget.ImageView.ScaleType.CENTER_CROP);
        portrait.setImageResource(avatar);
        portrait.setStrokeColor(ColorStateList.valueOf(OUTLINE));
        portrait.setStrokeWidth(dp(1));
        portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams avatarParams = new LinearLayout.LayoutParams(diameter, diameter);
        avatarParams.setMarginEnd(dp(16));
        item.addView(portrait, avatarParams);

        LinearLayout labels = column();
        labels.addView(title);
        TextView description = text(role, 13, MUTED);
        description.setPadding(0, dp(2), 0, 0);
        labels.addView(description);
        TextView profile = text("GitHub · " + handle + " ↗", 12, TEAL);
        profile.setPadding(0, dp(4), 0, 0);
        labels.addView(profile);
        labels.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        item.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));

        android.util.TypedValue selectable = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, selectable, true);
        item.setBackgroundResource(selectable.resourceId);
        item.setOnClickListener(action);
        item.setFocusable(true);
        item.setContentDescription(name + "，" + role + "，GitHub " + handle + "，打开 GitHub 主页");
        return item;
    }

    private void openGitHub(String title, String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException | SecurityException ignored) {
            showSelectable(title, "无法打开外部浏览器或其他可处理应用，请手动复制以下地址：\n\n"
                    + url);
        }
    }

    private void showChangelog() {
        showSelectable("更新日志", getString(R.string.update_log));
    }

    private void showAbout() {
        dialogBuilder().setTitle("GID 提取 · " + appVersion())
                .setMessage("从 Reqable HAR 或完整 HEX 提取已验证的好友 GID，查看原始报文。\n\n只支持现有已验证协议，不把任意数字猜测成 GID，也不会联网读取粘贴的链接。\n\n界面：Google Material Components / Material 3\n图标：Material Symbols Rounded；GitHub 标志来自 GitHub 官方资源\n贡献头像：对应 GitHub 账号的公开头像，随安装包离线提供\n\n原始报文与 WSS 登录 code 只保留在本次进程中；HAR 草稿不写入恢复状态，历史仅保存去重 GID。")
                .setNeutralButton("开源许可", (dialog, which) -> showLicenses())
                .setPositiveButton("知道了", null).show();
    }

    private void showLicenses() {
        store.loadLicenses();
    }

    private void beginHistorySelectionMode(String id) {
        if (historySelectionMode || store.historyLoading || store.historyMutations > 0
                || store.historyError != null || store.historyRecords.isEmpty()) return;
        boolean exists = false;
        for (HistoryStore.Record record : store.historyRecords) {
            if (record.id.equals(id)) { exists = true; break; }
        }
        if (!exists) return;
        historySelectionMode = true;
        selectedHistoryIds.clear();
        selectedHistoryIds.add(id);
        renderHistory();
    }

    private void cancelHistorySelectionMode() {
        if (!historySelectionMode) return;
        historySelectionMode = false;
        selectedHistoryIds.clear();
        renderHistory();
    }

    private void toggleSelectAllHistory() {
        if (!historySelectionMode || store.historyLoading || store.historyMutations > 0 || store.historyError != null) return;
        boolean allSelected = !store.historyRecords.isEmpty();
        for (HistoryStore.Record record : store.historyRecords)
            if (!selectedHistoryIds.contains(record.id)) { allSelected = false; break; }
        selectedHistoryIds.clear();
        if (!allSelected) for (HistoryStore.Record record : store.historyRecords) selectedHistoryIds.add(record.id);
        historyAdapter.notifyDataSetChanged();
        renderHistory();
    }

    private void toggleHistorySelection(String id) {
        if (!historySelectionMode || store.historyLoading || store.historyMutations > 0 || store.historyError != null) return;
        if (!selectedHistoryIds.add(id)) selectedHistoryIds.remove(id);
        historyAdapter.notifyDataSetChanged();
        renderHistory();
    }

    private void confirmDeleteSelectedHistory() {
        if (!historySelectionMode || store.historyLoading || store.historyMutations > 0 || store.historyError != null) return;
        final ArrayList<String> ids = new ArrayList<String>(selectedHistoryIds);
        if (ids.isEmpty()) { notice("请先勾选要删除的历史记录"); return; }
        dialogBuilder().setTitle("删除选中的 " + ids.size() + " 条历史？")
                .setMessage("将永久删除所选记录中保存的 GID。未选中的历史、当前解析结果和已导出文件不受影响。此操作无法撤销。")
                .setNegativeButton("取消", null)
                .setPositiveButton("删除 " + ids.size() + " 条", (dialog, which) -> store.deleteHistoryRecords(ids))
                .show();
    }

    private void confirmClearHistory() {
        dialogBuilder().setTitle("清理所有历史记录？")
                .setMessage("将删除本机保存的提取历史。当前结果、系统剪贴板和已导出文件不受影响。此操作无法撤销。")
                .setNegativeButton("取消", null).setPositiveButton("清理历史", (dialog, which) -> store.clearHistory()).show();
    }

    private void showHistory(final HistoryStore.Record record) {
        LinearLayout content = column();
        content.setPadding(dp(12), 0, dp(12), dp(8));
        TextView description = text(formatTime(record.createdAt) + " · " + record.source + "\n" + record.ids.size() + " 个 GID · 仅保存去重 ID，不包含原始报文", 13, MUTED);
        description.setPadding(dp(8), dp(8), dp(8), dp(12));
        content.addView(description);
        ListView ids = new ListView(this);
        ids.setDivider(null);
        ids.setAdapter(new BaseAdapter() {
            @Override public int getCount() { return record.ids.size(); }
            @Override public Object getItem(int p) { return record.ids.get(p); }
            @Override public long getItemId(int p) { return p; }
            @Override public View getView(int p, View reused, ViewGroup parent) {
                LinearLayout line;
                if (reused == null) {
                    line = row(); line.setMinimumHeight(dp(56)); line.setPadding(dp(8), 0, 0, 0);
                    TextView id = text("", 16, TEXT); id.setTypeface(Typeface.MONOSPACE);
                    line.addView(id, new LinearLayout.LayoutParams(0, -2, 1));
                    line.addView(iconButton(R.drawable.ic_content_copy, "复制此 GID", null));
                } else line = (LinearLayout) reused;
                String value = record.ids.get(p);
                ((TextView) line.getChildAt(0)).setText(value);
                line.getChildAt(1).setContentDescription("复制 GID " + value);
                line.getChildAt(1).setOnClickListener(v -> store.copyIds(Collections.singletonList(value), ","));
                return line;
            }
        });
        content.addView(ids, new LinearLayout.LayoutParams(-1, Math.max(dp(120), Math.min(dp(340), getResources().getDisplayMetrics().heightPixels * 40 / 100))));
        final AlertDialog dialog = dialogBuilder().setTitle("提取记录")
                .setView(content).setNegativeButton("关闭", null)
                .setNeutralButton("更多", null).setPositiveButton("复制全部", null).create();
        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> showHistoryCopyOptions(record));
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
                dialogBuilder().setTitle("记录操作")
                        .setItems(new String[]{"导出 GID TXT", "删除这条记录"}, (actions, which) -> {
                            if (which == 0) beginExport(ExportSpec.history(record.ids, store.newline ? "\n" : ","));
                            else dialogBuilder().setTitle("删除这条记录？")
                                    .setMessage("将删除该次提取保存的 GID。此操作无法撤销。")
                                    .setNegativeButton("取消", null).setPositiveButton("删除", (confirm, index) -> { dialog.dismiss(); store.deleteHistory(record.id); }).show();
                        }).show();
            });
        });
        historyDialog = dialog;
        dialog.setOnDismissListener(d -> { if (historyDialog == dialog) historyDialog = null; });
        dialog.show();
    }

    private void showHistoryCopyOptions(HistoryStore.Record record) {
        dialogBuilder().setTitle("复制全部 GID")
                .setItems(new String[]{"英文逗号分隔 ,", "每行一个 GID"}, (dialog, which) -> store.copyIds(record.ids, which == 0 ? "," : "\n"))
                .setNegativeButton("取消", null).show();
    }

    private String formatTime(long millis) {
        return new SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.getDefault()).format(new Date(millis));
    }

    private void navigate(int destination) {
        if (store.destination == destination) return;
        hideKeyboard();
        store.destination = destination;
        renderNavigation();
        if (destination == NAV_HISTORY) store.refreshHistory();
    }

    private void renderNavigation() {
        if (store.destination != NAV_HISTORY && store.destination != NAV_SETTINGS) store.destination = NAV_HOME;
        homePage.setVisibility(store.destination == NAV_HOME ? View.VISIBLE : View.GONE);
        historyPage.setVisibility(store.destination == NAV_HISTORY ? View.VISIBLE : View.GONE);
        settingsPage.setVisibility(store.destination == NAV_SETTINGS ? View.VISIBLE : View.GONE);
        toolbarTitle.setText(store.destination == NAV_HOME ? "GID 提取" : store.destination == NAV_HISTORY ? "历史记录" : "设置");
        toolbarSubtitle.setText(store.destination == NAV_HOME ? "离线解析，数据留在本机" : store.destination == NAV_HISTORY ? "随时找回之前提取的 GID" : "按你的习惯使用");
        toolbarSettings.setVisibility(store.destination == NAV_SETTINGS ? View.GONE : View.VISIBLE);
        if (navigation != null && navigation.getSelectedItemId() != store.destination) navigation.setSelectedItemId(store.destination);
        View visible = store.destination == NAV_HOME ? homePage : store.destination == NAV_HISTORY ? historyPage : settingsPage;
        if (ready && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            visible.animate().cancel(); visible.setAlpha(.55f);
            visible.animate().alpha(1f).setDuration(140).start();
        }
    }

    private void renderHistory() {
        if (boundHistory != store.historyRecords) {
            boundHistory = store.historyRecords;
            historyAdapter.setItems(store.historyRecords);
            LinkedHashSet<String> currentIds = new LinkedHashSet<String>();
            for (HistoryStore.Record record : store.historyRecords) currentIds.add(record.id);
            selectedHistoryIds.retainAll(currentIds);
        } else historyAdapter.notifyDataSetChanged();
        if (store.historyRecords.isEmpty() && historySelectionMode) {
            historySelectionMode = false;
            selectedHistoryIds.clear();
        }
        String historyCount = store.historyRecords.size() + " 次提取 · 最多保留 20 次 / 8 MiB · 仅存 GID";
        String historyHint = historySelectionMode
                ? selectedHistoryIds.size() + " 条已选 · 点按记录切换选择，关闭按钮退出"
                : "点按卡片查看 · 长按任意位置勾选";
        historyStatus.setText(store.historyLoading ? "正在读取本地历史…" : store.historyError != null ? store.historyError
                : historyCount + "\n" + historyHint);
        historyStatus.setTextColor(store.historyError == null ? MUTED : ERROR);
        boolean hasRecords = !store.historyRecords.isEmpty();
        boolean idle = !store.historyLoading && store.historyMutations == 0 && store.historyError == null;
        historySelectionActions.setVisibility(historySelectionMode ? View.VISIBLE : View.GONE);
        boolean allSelected = hasRecords && selectedHistoryIds.size() == store.historyRecords.size();
        historySelectAllButton.setText(allSelected ? "取消全选" : "全选");
        historySelectAllButton.setEnabled(idle && hasRecords);
        historyDeleteSelectedButton.setText("删除选中 (" + selectedHistoryIds.size() + ")");
        historyDeleteSelectedButton.setEnabled(idle && !selectedHistoryIds.isEmpty());
    }

    private void showResultMenu() {
        dialogBuilder().setTitle("解析操作")
                .setItems(new String[]{"查看完整解析统计", "手动输入完整 HEX", "清空当前解析结果"}, (dialog, which) -> {
                    if (which == 0) showStats();
                    else if (which == 1) showHexInput();
                    else dialogBuilder().setTitle("清空当前结果？")
                            .setMessage("释放当前报文与 GID。历史和已导出的文件会保留。")
                            .setNegativeButton("取消", null).setPositiveButton("清空", (confirm, item) -> { closeDetails(); store.clear(); }).show();
                }).show();
    }

    private void showStats() {
        Model model = store.model;
        if (model == null) { notice("尚无解析结果"); return; }
        Core.Result result = model.result;
        showSelectable("当前结果的解析统计", ResultText.title(result, model.unique.size())
                + "\n" + ResultText.explanation(result, model.harSource)
                + "\n\n" + ResultText.codeStatus(result, model.harSource)
                + (model.harSource ? "\nWSS 连接：" + result.connections : "\n来源：完整 HEX")
                + "\n扫描消息：" + result.scanned + "\n成功解码二进制负载：" + result.decoded
                + "\n无效或不支持的二进制帧：" + result.invalidBinaryFrames
                + "\n有效外层 Protobuf：" + result.protobufMessages + "\n外层 Protobuf 校验失败：" + result.invalidProtobufFrames
                + "\nfriendpb 消息：" + result.friendServiceMessages + "\n已支持响应头：" + result.supportedFriendResponses
                + "\n不支持的好友消息：" + result.unsupportedFriendMessages
                + "\n好友消息头校验失败：" + result.malformedFriendHeaders
                + "\n有效响应结构：" + result.validFriendResponses + "\n响应结构校验失败：" + result.malformedFriendResponses
                + "\n候选好友记录：" + result.candidateFriendRecords + "\n未通过校验的记录：" + result.malformedFriendRecords
                + "\n保留报文：" + model.messages.size() + "\n请求：" + model.requests + " / 响应：" + model.responses
                + " / 推送：" + model.pushes + " / 未知：" + model.unknown + "\n好友出现次数：" + model.occurrences.size()
                + "\n去重 GID：" + model.unique.size() + "\n原始负载：" + model.bytes + " 字节\n\n统计属于当前显示的解析结果，不含请求地址。无效帧计数包含文本帧、缺失负载或 Base64 校验失败，不能据此推断具体原因。");
    }

    private LinearLayout buildMessagePage() {
        LinearLayout page = column();
        final LinearLayout filters = column();
        final HeaderScrollView filterScroll = new HeaderScrollView(this);
        filterScroll.addView(filters, new ScrollView.LayoutParams(-1, -2));
        filterScroll.setVisibility(View.GONE);
        final Button toggleFilters = button("筛选报文", null);
        toggleFilters.setOnClickListener(v -> {
            boolean expanded = filterScroll.getVisibility() != View.VISIBLE;
            filterScroll.setVisibility(expanded ? View.VISIBLE : View.GONE);
            toggleFilters.setText(expanded ? "收起筛选" : "筛选报文");
        });
        page.addView(toggleFilters);
        page.addView(filterScroll, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout first = row();
        connectionSpinner = spinner(); flowSpinner = spinner();
        addLabeledSpinner(first, "连接", connectionSpinner);
        addLabeledSpinner(first, "方向（HAR 原值）", flowSpinner);
        filters.addView(first);
        LinearLayout second = row();
        typeSpinner = spinner(); methodSpinner = spinner();
        addLabeledSpinner(second, "类型", typeSpinner);
        addLabeledSpinner(second, "方法", methodSpinner);
        filters.addView(second);
        setSpinner(flowSpinner, Arrays.asList("全部方向", "flow = 0", "flow = 1", "未知（-1）"));
        setSpinner(typeSpinner, Arrays.asList("全部类型", "请求（1）", "响应（2）", "推送（3）", "未知（0）"));
        AdapterView.OnItemSelectedListener changed = new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) { }
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (!bindingFilters) updateFilter();
            }
        };
        connectionSpinner.setOnItemSelectedListener(changed);
        flowSpinner.setOnItemSelectedListener(changed);
        typeSpinner.setOnItemSelectedListener(changed);
        methodSpinner.setOnItemSelectedListener(changed);
        LinearLayout tools = row();
        messageCount = text("", 12, MUTED);
        tools.addView(messageCount, new LinearLayout.LayoutParams(0, -2, 1));
        exportMessagesButton = button("导出筛选报文 TXT", new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (store.filtered.isEmpty()) { notice("当前没有可导出的报文"); return; }
                beginExport(ExportSpec.messages(store.filtered));
            }
        });
        tools.addView(exportMessagesButton);
        page.addView(tools);
        ListView list = new NestedListView(this);
        list.setDividerHeight(dp(1));
        list.setFastScrollEnabled(true);
        list.setClipToPadding(false);
        messageAdapter = new MessageAdapter();
        list.setAdapter(messageAdapter);
        list.setEmptyView(emptyView(page, "没有匹配报文\n选择 HAR 或粘贴完整 HEX；也可调整筛选条件。"));
        page.addView(list, new LinearLayout.LayoutParams(-1, 0, 1));
        list.setOnItemClickListener(new AdapterView.OnItemClickListener() {
            @Override public void onItemClick(AdapterView<?> parent, View view, int position, long id) {
                showMessage(messageAdapter.items.get(position));
            }
        });
        return page;
    }

    private LinearLayout buildFriendPage() {
        LinearLayout page = column();
        LinearLayout controls = column();
        HeaderScrollView controlScroll = new HeaderScrollView(this);
        friendControls = controlScroll;
        controlScroll.addView(controls, new ScrollView.LayoutParams(-1, -2));
        page.addView(controlScroll, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout title = row();
        friendCount = text("", 12, MUTED);
        friendCount.setPadding(dp(4), dp(4), 0, dp(4));
        title.addView(friendCount, new LinearLayout.LayoutParams(0, -2, 1));
        final LinearLayout advanced = column();
        advanced.setVisibility(View.GONE);
        title.addView(iconButton(R.drawable.ic_more_horiz, "去重、分隔方式与前 500 个 GID", v -> advanced.setVisibility(advanced.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE)));
        controls.addView(title);
        LinearLayout copyRow = row();
        copyAllButton = tonalButton("复制全部", v -> copyFriends(0));
        ((MaterialButton) copyAllButton).setIconResource(R.drawable.ic_content_copy);
        copyRow.addView(copyAllButton, new LinearLayout.LayoutParams(0, -2, 1));
        exportIdsButton = iconButton(R.drawable.ic_download, "导出 GID TXT", v -> {
            List<Core.Friend> friends = selectedFriends();
            if (friends.isEmpty()) { notice("尚无可导出的好友 GID"); return; }
            beginExport(ExportSpec.ids(friends, store.newline ? "\n" : ","));
        });
        copyRow.addView(exportIdsButton);
        controls.addView(copyRow);
        deduplicate = new MaterialCheckBox(this);
        deduplicate.setText("按 GID 去重，保留最后一次");
        deduplicate.setTextSize(14);
        deduplicate.setChecked(store.dedup);
        deduplicate.setOnCheckedChangeListener((button, checked) -> {
            if (!bindingFriends) { store.dedup = checked; renderFriends(); }
        });
        advanced.addView(deduplicate);
        LinearLayout options = row();
        options.setPadding(dp(8), 0, 0, 0);
        options.addView(text("复制分隔", 13, MUTED));
        separatorSpinner = spinner();
        setSpinner(separatorSpinner, Arrays.asList("英文逗号 ,", "每行一个"));
        separatorSpinner.setSelection(store.newline ? 1 : 0);
        options.addView(separatorSpinner, new LinearLayout.LayoutParams(0, dp(48), 1));
        separatorSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onNothingSelected(AdapterView<?> parent) { }
            @Override public void onItemSelected(AdapterView<?> parent, View v, int position, long id) { store.newline = position == 1; }
        });
        advanced.addView(options);
        copy500Button = button("复制前 500 个 GID", v -> copyFriends(500));
        advanced.addView(copy500Button);
        TextView order = text("按等级降序，同级按 ID 排序。点击记录可查看来源。", 12, MUTED);
        order.setPadding(dp(8), 0, dp(8), dp(8));
        advanced.addView(order);
        controls.addView(advanced);
        FrameLayout results = new FrameLayout(this);
        page.addView(results, new LinearLayout.LayoutParams(-1, 0, 1));
        ListView list = new NestedListView(this);
        list.setFastScrollEnabled(true);
        list.setDivider(null); list.setDividerHeight(dp(8));
        list.setClipToPadding(false); list.setPadding(0, dp(4), 0, dp(8));
        friendAdapter = new FriendAdapter();
        list.setAdapter(friendAdapter);
        LinearLayout empty = emptyState(R.drawable.ic_search, "等待提取 GID", "导入 HAR 或粘贴完整 HEX\n仅提取已验证的好友响应；其他数据可查看报文");
        friendEmptyTitle = (TextView) empty.getChildAt(1);
        friendEmptyDescription = (TextView) empty.getChildAt(2);
        ScrollView emptyScroll = new ScrollView(this);
        emptyScroll.setFillViewport(true);
        emptyScroll.addView(empty, new ScrollView.LayoutParams(-1, -2));
        results.addView(emptyScroll, new FrameLayout.LayoutParams(-1, -1));
        results.addView(list, new FrameLayout.LayoutParams(-1, -1));
        list.setEmptyView(emptyScroll);
        list.setOnItemClickListener((parent, view, position, id) -> showFriend(friendAdapter.items.get(position)));
        return page;
    }

    private TextView emptyView(LinearLayout page, String value) {
        TextView empty = text(value, 14, MUTED);
        empty.setGravity(Gravity.CENTER);
        empty.setPadding(dp(12), dp(12), dp(12), dp(12));
        page.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        return empty;
    }

    private void updateFilter() {
        Model model = store.model;
        if (model == null) return;
        int ci = connectionSpinner.getSelectedItemPosition();
        int fi = flowSpinner.getSelectedItemPosition();
        int ti = typeSpinner.getSelectedItemPosition();
        int mi = methodSpinner.getSelectedItemPosition();
        int connection = ci > 0 && ci <= model.connections.size() ? model.connections.get(ci - 1) : -1;
        int flow = fi == 1 ? 0 : fi == 2 ? 1 : fi == 3 ? -1 : ALL_FLOW;
        int type = ti == 1 ? 1 : ti == 2 ? 2 : ti == 3 ? 3 : ti == 4 ? 0 : -1;
        String method = mi > 0 && mi <= model.methods.size() ? model.methods.get(mi - 1) : null;
        Filter filter = new Filter(connection, flow, type, method);
        if (!filter.equalsFilter(store.filter)) store.filterMessages(filter);
    }

    private void bindFilters() {
        bindingFilters = true;
        List<String> connections = new ArrayList<>();
        connections.add("全部连接");
        List<String> methods = new ArrayList<>();
        methods.add("全部方法");
        Model model = store.model;
        if (model != null) {
            for (Integer value : model.connections) connections.add("连接 " + value);
            for (String value : model.methods) methods.add(value.isEmpty() ? "（未知方法）" : preview(value, 120));
        }
        setSpinner(connectionSpinner, connections);
        setSpinner(methodSpinner, methods);
        syncFilterSelections();
        bindingFilters = false;
    }

    private void syncFilterSelections() {
        bindingFilters = true;
        Model model = store.model;
        int ci = model == null ? -1 : model.connections.indexOf(store.filter.connection);
        int mi = model == null || store.filter.method == null ? -1 : model.methods.indexOf(store.filter.method);
        connectionSpinner.setSelection(ci + 1);
        methodSpinner.setSelection(mi + 1);
        flowSpinner.setSelection(store.filter.flow == 0 ? 1 : store.filter.flow == 1 ? 2 : store.filter.flow == -1 ? 3 : 0);
        typeSpinner.setSelection(store.filter.type == -1 ? 0 : store.filter.type == 0 ? 4 : store.filter.type);
        boundFilter = store.filter;
        bindingFilters = false;
    }

    private void render() {
        if (destroyed || isFinishing() || !ready) return;
        boolean busy = store.active != null;
        boolean picking = store.pickerOpen;
        if ((busy || picking) && (loginCodeDialog != null || loginCodeConfirmDialog != null)) closeLoginCode();
        if ((busy || picking || store.historyMutations > 0)
                && (sourceCleanupDialog != null || duplicateImportDialog != null)) closeImportDialogs();
        if (boundModel != store.model || boundFilter == null) {
            closeLoginCode();
            closeImportDialogs();
            boundModel = store.model;
            renderNavigation();
            bindFilters();
            boundFriends = null;
        } else if (boundFilter != store.filter) {
            syncFilterSelections();
        }
        status.setText(busy ? store.busyLabel + (store.active.cancellable ? "，可随时取消…" : "，请等待来源返回结果…")
                : store.feedback + (store.filterRunning ? "\n正在筛选…" : ""));
        status.setTextColor(store.error && !busy ? ERROR : MUTED);
        progress.setVisibility(busy || store.filterRunning ? View.VISIBLE : View.GONE);
        cancelButton.setVisibility(busy && store.active.cancellable || !busy && store.filterRunning ? View.VISIBLE : View.GONE);
        importButton.setEnabled(!busy && !picking);
        hexButton.setEnabled(!busy && !picking);
        updateInputState();
        Model model = store.model;
        renderInputExpansion();
        renderLoginCode();
        renderSourceCard();
        summary.setText(model == null ? "提取结果" : ResultText.title(model.result, model.unique.size()));
        summary.setContentDescription(model == null ? "提取结果，尚未导入"
                : "当前显示的解析结果，" + ResultText.title(model.result, model.unique.size()) + "。"
                        + ResultText.explanation(model.result, model.harSource));
        int warningCount = model == null ? 0 : model.result.warnings.size();
        warningsButton.setVisibility(warningCount > 0 ? View.VISIBLE : View.GONE);
        warningsButton.setText("解析提示");
        connectionSpinner.setEnabled(model != null && !busy);
        flowSpinner.setEnabled(model != null && !busy);
        typeSpinner.setEnabled(model != null && !busy);
        methodSpinner.setEnabled(model != null && !busy);
        if (boundMessages != store.filtered) {
            boundMessages = store.filtered;
            messageAdapter.setItems(store.filtered);
        }
        messageCount.setText("显示 " + store.filtered.size() + (model == null ? " 条" : " / " + model.messages.size() + " 条，保持捕获顺序"));
        exportMessagesButton.setEnabled(!busy && !picking && !store.filterRunning && !store.filtered.isEmpty());
        renderFriends();
        renderTabs();
        renderHistory();
        renderDetail();
        if (resumed) {
            String notification = store.takeNotice();
            if (notification != null) notice(notification);
            showPendingImportDialogs();
        }
    }

    private void renderTabs() {
        messagePage.setVisibility(store.tab == 0 ? View.VISIBLE : View.GONE);
        friendPage.setVisibility(store.tab == 1 ? View.VISIBLE : View.GONE);
        styleSelection((MaterialButton) messagesTab, store.tab == 0);
        styleSelection((MaterialButton) friendsTab, store.tab == 1);
    }

    private List<Core.Friend> selectedFriends() {
        return store.model == null ? Collections.<Core.Friend>emptyList()
                : store.dedup ? store.model.unique : store.model.occurrences;
    }

    private void renderFriends() {
        List<Core.Friend> friends = selectedFriends();
        bindingFriends = true;
        deduplicate.setChecked(store.dedup);
        bindingFriends = false;
        if (boundFriends != friends) { boundFriends = friends; friendAdapter.setItems(friends); }
        Model model = store.model;
        friendEmptyTitle.setText(model == null ? "等待提取 GID" : "当前结果未提取到 GID");
        friendEmptyDescription.setText(model == null ? "导入 HAR 或粘贴完整 HEX\n仅提取已验证的好友响应；其他数据可查看报文"
                : ResultText.explanation(model.result, model.harSource) + "\n\n" + ResultText.codeStatus(model.result, model.harSource));
        friendControls.setVisibility(friends.isEmpty() ? View.GONE : View.VISIBLE);
        friendCount.setText(model == null ? "暂无好友" : (store.dedup ? "去重 " : "全部记录 ") + friends.size()
                + " 条 · 等级降序");
        boolean enabled = store.active == null && !store.pickerOpen && !friends.isEmpty();
        copyAllButton.setEnabled(enabled);
        copy500Button.setEnabled(enabled);
        exportIdsButton.setEnabled(enabled);
    }

    private void chooseHar() {
        if (store.active != null || store.pickerOpen) return;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        try {
            store.pickerOpen = true;
            startActivityForResult(intent, OPEN_HAR);
            render();
        } catch (ActivityNotFoundException e) {
            store.pickerOpen = false;
            store.report("此设备没有可用的系统文件选择器。可先使用手动 HEX。", true);
        }
    }

    private void showHexInput() {
        if (store.active != null) return;
        LinearLayout content = column();
        content.setPadding(dp(18), dp(8), dp(18), 0);
        content.addView(text("粘贴一条完整报文；支持连续 HEX、空白和 0x 前缀。多个报文请导入 HAR，避免拼接后失去边界。", 13, MUTED));
        final TextInputLayout field = new TextInputLayout(this);
        field.setHint("完整原始 HEX");
        field.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        final EditText input = new TextInputEditText(field.getContext());
        input.setTextColor(TEXT);
        input.setHintTextColor(MUTED);
        input.setTypeface(Typeface.MONOSPACE);
        input.setTextSize(14);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(6);
        input.setMaxLines(12);
        input.setSingleLine(false);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        input.setSaveEnabled(false);
        input.setHint("例如：0A 02 08 01 …");
        field.addView(input, new LinearLayout.LayoutParams(-1, -2));
        content.addView(field, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialog = dialogBuilder()
                .setTitle("手动 HEX")
                .setView(content)
                .setNegativeButton("取消", null)
                .setPositiveButton("解析完整输入", null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String value = input.getText().toString();
            if (value.trim().isEmpty()) { input.setError("请输入 HEX"); return; }
            dialog.dismiss();
            store.importHex(value);
        }));
        dialog.getWindow();
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
    }

    private void beginExport(ExportSpec spec) {
        if (store.active != null || store.pickerOpen) return;
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("text/plain");
        String time = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(new Date());
        intent.putExtra(Intent.EXTRA_TITLE, (spec.ids ? "friend_ids_" : "friendhar_messages_") + time + ".txt");
        intent.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        store.pendingExport = spec;
        try {
            store.pickerOpen = true;
            startActivityForResult(intent, SAVE_TXT);
            render();
        } catch (ActivityNotFoundException e) {
            store.pickerOpen = false;
            store.pendingExport = null;
            store.report("此设备没有可用的系统文档保存器。", true);
        }
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != OPEN_HAR && requestCode != SAVE_TXT) return;
        store.pickerOpen = false;
        Uri uri = data == null ? null : data.getData();
        if (requestCode == OPEN_HAR) {
            if (resultCode == RESULT_OK && uri != null) store.importHar(uri);
            else store.report("已取消选择；保留当前解析结果。", false);
        } else {
            ExportSpec spec = store.pendingExport;
            store.pendingExport = null;
            if (resultCode == RESULT_OK && uri != null && spec != null) store.export(uri, spec);
            else if (resultCode == RESULT_OK && spec == null) store.report("原数据已被系统回收，请重新导入后导出。", true);
            else store.report("已取消保存；保留当前解析结果。", false);
        }
        render();
    }

    private void copyFriends(int limit) {
        List<Core.Friend> friends = selectedFriends();
        if (friends.isEmpty()) { notice("尚无可复制的好友 ID"); return; }
        store.copy(CopySpec.ids(friends, store.newline ? "\n" : ",", limit));
    }

    private void showWarnings() {
        if (store.model == null || store.model.result.warnings.isEmpty()) return;
        Core.Result result = store.model.result;
        StringBuilder value = new StringBuilder("以下提示属于当前显示的解析结果，不显示请求地址。未知业务仅保留原始报文，不推断好友字段。\n\n");
        value.append("无效或不支持的二进制帧：").append(result.invalidBinaryFrames)
                .append("\n外层 Protobuf 校验失败：").append(result.invalidProtobufFrames)
                .append("\n好友头 / 响应结构 / 记录校验失败：").append(result.malformedFriendHeaders)
                .append(" / ").append(result.malformedFriendResponses).append(" / ").append(result.malformedFriendRecords)
                .append("\n不支持的文本帧也会被跳过，并不代表超过 16 MiB。\n\n");
        java.util.LinkedHashMap<String, Integer> grouped = new java.util.LinkedHashMap<>();
        for (String warning : store.model.result.warnings) {
            String label = "已跳过无效、非二进制或超过 16 MiB 的 WebSocket 帧。".equals(warning)
                    ? "跳过当前不支持或无效的帧；可能是文本帧、缺少二进制负载、Base64 无效或超限。" : warning;
            Integer count = grouped.get(label); grouped.put(label, count == null ? 1 : count + 1);
        }
        for (Map.Entry<String, Integer> entry : grouped.entrySet())
            value.append("• ").append(entry.getKey()).append(entry.getValue() > 1 ? "（同类提示 " + entry.getValue() + " 次）" : "").append('\n');
        value.append("\n提示最多保留 64 条，合并次数不代表全部跳帧数。完整统计请查看解析统计。");
        showSelectable("解析提示", value.toString());
    }

    private void showFriend(final Core.Friend friend) {
        String source = source(friend.connection, friend.entryIndex, friend.messageIndex, friend.method, friend.timestamp);
        TextView value = text("ID：" + friend.id + "\n昵称：" + preview(friend.nickname, 1024) + "\n等级：" + friend.level
                + "\n\n来源：\n" + source + "\n\n此记录通过已验证的好友响应字段规则提取。", 15, TEXT);
        value.setTextIsSelectable(true);
        value.setPadding(dp(20), dp(14), dp(20), dp(14));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(value);
        AlertDialog.Builder builder = dialogBuilder().setTitle("好友与来源")
                .setView(scroll).setNegativeButton("关闭", null);
        final Core.Message origin = store.model == null ? null : store.model.sources.get(sourceKey(friend.connection, friend.entryIndex, friend.messageIndex));
        if (origin != null) builder.setPositiveButton("查看来源报文", (dialog, which) -> showMessage(origin));
        builder.show();
    }

    private void showSelectable(String title, String value) {
        TextView text = text(value, 14, TEXT);
        text.setTextIsSelectable(true);
        text.setPadding(dp(18), dp(12), dp(18), dp(12));
        ScrollView scroll = new ScrollView(this);
        scroll.addView(text);
        dialogBuilder().setTitle(title).setView(scroll).setPositiveButton("关闭", null).show();
    }

    private void showMessage(Core.Message message) {
        store.requestDetail(message, 0, 0);
        openDetailDialog();
    }

    private void openDetailDialog() {
        if (detailDialog != null || store.detailMessage == null) return;
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout layout = column();
        layout.setBackgroundColor(NAVY);
        layout.setPadding(dp(12), dp(10), dp(12), dp(8));
        LinearLayout controls = column();
        HeaderScrollView controlScroll = new HeaderScrollView(this);
        controlScroll.addView(controls, new ScrollView.LayoutParams(-1, -2));
        layout.addView(controlScroll, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout heading = row();
        TextView title = text("报文详情", 20, TEXT);
        heading.addView(title, new LinearLayout.LayoutParams(0, -2, 1));
        heading.addView(button("关闭", v -> dialog.dismiss()));
        controls.addView(heading);
        detailMetadata = text("", 12, MUTED);
        detailMetadata.setTextIsSelectable(true);
        detailMetadata.setPadding(0, dp(5), 0, dp(4));
        detailMetadata.setMaxLines(8);
        controls.addView(detailMetadata);
        TextView explanation = text("数值字段表示原始结构；树中嵌套为启发式推断，未经确认。仅已验证好友响应具有 ID / 昵称 / 等级语义。", 12, TEAL);
        controls.addView(explanation);
        LinearLayout modes = row();
        detailTree = button("报文树", v -> changeDetailMode(0));
        detailPlain = button("文本", v -> changeDetailMode(1));
        detailHex = button("完整 HEX", v -> changeDetailMode(2));
        addEqual(modes, detailTree); addEqual(modes, detailPlain); addEqual(modes, detailHex);
        controls.addView(modes);
        LinearLayout copy = row();
        detailCopy = button("复制当前表示", v -> {
            if (store.detailMessage != null) store.copy(CopySpec.message(store.detailMessage, store.detailMode));
        });
        detailHexCopy = button("复制完整 HEX", v -> {
            if (store.detailMessage != null) store.copy(CopySpec.message(store.detailMessage, 2));
        });
        addEqual(copy, detailCopy); addEqual(copy, detailHexCopy);
        controls.addView(copy);
        detailExport = button("导出本报文 TXT（含完整 HEX / 树 / 文本）", v -> {
            if (store.detailMessage != null) beginExport(ExportSpec.messages(Collections.singletonList(store.detailMessage)));
        });
        controls.addView(detailExport);
        LinearLayout paging = row();
        detailPrevious = button("上一页", v -> {
            if (store.detailMessage != null) store.requestDetail(store.detailMessage, store.detailMode, store.detailPage - 1);
        });
        detailNext = button("下一页", v -> {
            if (store.detailMessage != null) store.requestDetail(store.detailMessage, store.detailMode, store.detailPage + 1);
        });
        paging.addView(detailPrevious);
        detailPageLabel = text("", 12, MUTED);
        detailPageLabel.setGravity(Gravity.CENTER);
        paging.addView(detailPageLabel, new LinearLayout.LayoutParams(0, -2, 1));
        paging.addView(detailNext);
        controls.addView(paging);
        detailScroll = new ScrollView(this);
        detailScroll.setFillViewport(true);
        detailText = text("", 13, TEXT);
        detailText.setTypeface(Typeface.MONOSPACE);
        detailText.setTextIsSelectable(true);
        detailText.setPadding(dp(8), dp(8), dp(8), dp(16));
        detailText.setBackgroundColor(PANEL);
        detailScroll.addView(detailText, new ScrollView.LayoutParams(-1, -2));
        layout.addView(detailScroll, new LinearLayout.LayoutParams(-1, 0, 1));
        dialog.setContentView(layout);
        dialog.setOnDismissListener(d -> {
            detailDialog = null;
            if (!destroyed) store.closeDetail();
        });
        detailDialog = dialog;
        protectDialog(dialog);
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setLayout(-1, -1);
            applyInsets(window, layout);
        }
        renderDetail();
    }

    private void changeDetailMode(int mode) {
        if (store.detailMessage != null) store.requestDetail(store.detailMessage, mode, 0);
    }

    private void renderDetail() {
        if (detailDialog == null || store.detailMessage == null) return;
        Core.Message message = store.detailMessage;
        detailMetadata.setText(metadata(message));
        detailTree.setTextColor(store.detailMode == 0 ? TEAL : MUTED);
        detailPlain.setTextColor(store.detailMode == 1 ? TEAL : MUTED);
        detailHex.setTextColor(store.detailMode == 2 ? TEAL : MUTED);
        detailCopy.setText(store.detailMode == 2 ? "复制完整 HEX" : store.detailMode == 0 ? "复制完整树" : "复制完整文本");
        detailHexCopy.setVisibility(store.detailMode == 2 ? View.GONE : View.VISIBLE);
        boolean canCopy = store.active == null;
        detailCopy.setEnabled(canCopy);
        detailHexCopy.setEnabled(canCopy);
        detailExport.setEnabled(canCopy && !store.pickerOpen);
        detailPrevious.setEnabled(!store.detailLoading && store.detailPage > 0);
        detailNext.setEnabled(!store.detailLoading && store.detailPage + 1 < store.detailPages);
        detailPageLabel.setText(store.detailLoading ? "正在生成…" : "第 " + (store.detailPage + 1) + " / " + store.detailPages + " 页\n" + store.detailRange);
        String value = store.detailLoading ? "正在后台解析…" : store.detailText;
        if (!value.contentEquals(detailText.getText())) {
            detailText.setText(value);
            detailScroll.scrollTo(0, 0);
        }
    }

    private void closeDetails() {
        if (detailDialog != null) detailDialog.dismiss();
        else store.closeDetail();
    }

    private static String metadata(Core.Message message) { return metadata(message, false); }

    private static String metadata(Core.Message message, boolean full) {
        return "连接 " + message.connection + " · 条目 " + (message.entryIndex + 1) + " · 帧 " + (message.messageIndex + 1)
                + " · flow=" + message.flow + " · " + typeName(message.type)
                + "\n服务：" + (full ? message.service : preview(message.service, 200))
                + "\n方法：" + (full ? message.method : preview(message.method, 200))
                + " · 序列：" + (full ? message.sequence : preview(message.sequence, 100))
                + "\n时间：" + (full ? message.timestamp : preview(message.timestamp, 100))
                + "\n原始 " + message.raw.length + " 字节 · 已验证好友 " + message.friends.size() + " 条";
    }

    private static String preview(String value, int length) {
        return value.length() <= length ? value : value.substring(0, length) + "…（长文本；TXT 含全文）";
    }

    private static String source(int connection, int entry, int frame, String method, String timestamp) {
        return "连接 " + connection + " · HAR 条目 " + (entry + 1) + " · 帧 " + (frame + 1)
                + "\n方法：" + preview(method, 200) + "\n时间：" + preview(timestamp, 100);
    }

    private static String sourceKey(int connection, int entry, int frame) {
        return connection + ":" + entry + ":" + frame;
    }

    private static String typeName(int type) {
        return type == 1 ? "请求（1）" : type == 2 ? "响应（2）" : type == 3 ? "推送（3）" : "未知（" + type + "）";
    }

    private void notice(String value) {
        if (destroyed || coordinator == null) return;
        if (snackbar != null) snackbar.dismiss();
        View anchor = detailDialog != null && detailText != null ? detailText
                : historyDialog != null && historyDialog.isShowing() && historyDialog.getWindow() != null
                ? historyDialog.getWindow().getDecorView().findViewById(android.R.id.content) : coordinator;
        if (anchor == null) anchor = coordinator;
        snackbar = Snackbar.make(anchor, value, Snackbar.LENGTH_LONG);
        if (anchor == coordinator && navigation != null) snackbar.setAnchorView(navigation);
        snackbar.setTextMaxLines(4);
        snackbar.show();
    }
    private void resolvePalette() {
        NAVY = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurface, "surface");
        PANEL = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSurfaceContainerLow, "container");
        TEXT = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurface, "onSurface");
        MUTED = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSurfaceVariant, "onSurfaceVariant");
        TEAL = MaterialColors.getColor(this, com.google.android.material.R.attr.colorPrimary, "primary");
        ERROR = MaterialColors.getColor(this, com.google.android.material.R.attr.colorError, "error");
        OUTLINE = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOutlineVariant, "outlineVariant");
        PRIMARY_CONTAINER = MaterialColors.getColor(this, com.google.android.material.R.attr.colorSecondaryContainer, "secondaryContainer");
        ON_PRIMARY_CONTAINER = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnSecondaryContainer, "onSecondaryContainer");
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private LinearLayout column() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.VERTICAL); return v; }
    private LinearLayout row() { LinearLayout v = new LinearLayout(this); v.setOrientation(LinearLayout.HORIZONTAL); v.setGravity(Gravity.CENTER_VERTICAL); return v; }
    private TextView text(String value, int size, int color) {
        TextView v = new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        v.setLineSpacing(dp(2), 1); return v;
    }
    private ColorStateList stateColors(int enabled, int disabled) {
        return new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[0]}, new int[]{disabled, enabled});
    }
    private int alpha(int color, int alpha) { return (color & 0x00ffffff) | (alpha << 24); }
    private MaterialButton button(String value, View.OnClickListener listener) {
        MaterialButton v = new MaterialButton(this); v.setText(value); v.setTextSize(14); v.setAllCaps(false);
        v.setMinWidth(0); v.setMinimumWidth(0); v.setMinHeight(dp(48)); v.setMinimumHeight(dp(48));
        v.setInsetTop(dp(4)); v.setInsetBottom(dp(4));
        v.setPadding(dp(12), dp(4), dp(12), dp(4));
        v.setCornerRadius(dp(24)); v.setElevation(0); v.setStateListAnimator(null);
        v.setStrokeWidth(0);
        v.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        v.setTextColor(stateColors(TEAL, alpha(TEXT, 97)));
        v.setIconTint(stateColors(TEAL, alpha(TEXT, 97)));
        v.setOnClickListener(listener); return v;
    }
    private MaterialButton filledButton(String value, View.OnClickListener listener) {
        MaterialButton v = button(value, listener);
        v.setBackgroundTintList(stateColors(TEAL, MaterialColors.layer(NAVY, TEXT, .12f)));
        int foreground = MaterialColors.getColor(this, com.google.android.material.R.attr.colorOnPrimary, "onPrimary");
        v.setTextColor(stateColors(foreground, MaterialColors.layer(NAVY, TEXT, .38f)));
        v.setIconTint(stateColors(foreground, MaterialColors.layer(NAVY, TEXT, .38f)));
        return v;
    }
    private MaterialButton tonalButton(String value, View.OnClickListener listener) {
        MaterialButton v = button(value, listener);
        v.setBackgroundTintList(stateColors(PRIMARY_CONTAINER, MaterialColors.layer(NAVY, TEXT, .12f)));
        v.setTextColor(stateColors(ON_PRIMARY_CONTAINER, MaterialColors.layer(NAVY, TEXT, .38f)));
        v.setIconTint(stateColors(ON_PRIMARY_CONTAINER, MaterialColors.layer(NAVY, TEXT, .38f)));
        return v;
    }
    private MaterialButton iconButton(int icon, String description, View.OnClickListener listener) {
        MaterialButton v = button("", listener);
        v.setIconResource(icon); v.setIconSize(dp(24)); v.setIconPadding(0);
        v.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        v.setPadding(dp(12), dp(12), dp(12), dp(12));
        v.setContentDescription(description); v.setTooltipText(description);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        return v;
    }
    private void styleSelection(MaterialButton button, boolean selected) {
        button.setBackgroundTintList(ColorStateList.valueOf(selected ? PRIMARY_CONTAINER : Color.TRANSPARENT));
        button.setTextColor(selected ? ON_PRIMARY_CONTAINER : MUTED);
        button.setSelected(selected);
        button.setContentDescription(button.getText() + (selected ? "，已选中" : ""));
    }
    private MaterialCardView card(View content) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(16)); card.setCardElevation(0); card.setStrokeWidth(0);
        card.setCardBackgroundColor(PANEL);
        card.addView(content, new FrameLayout.LayoutParams(-1, -2));
        return card;
    }
    private void addCard(LinearLayout parent, View content) {
        MaterialCardView card = card(content);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = dp(12); parent.addView(card, params);
    }
    private void sectionLabel(LinearLayout parent, String label) {
        TextView title = text(label, 13, TEAL);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        title.setPadding(dp(16), dp(12), 0, dp(10)); parent.addView(title);
    }
    private View settingRow(int icon, String title, String description, View.OnClickListener action) {
        LinearLayout row = row(); row.setPadding(dp(16), dp(14), dp(16), dp(14)); row.setMinimumHeight(dp(72));
        android.widget.ImageView symbol = new android.widget.ImageView(this);
        int iconColor = icon == R.drawable.ic_github
                ? ((getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                        == Configuration.UI_MODE_NIGHT_YES ? Color.WHITE : Color.BLACK)
                : MUTED;
        symbol.setImageResource(icon); symbol.setImageTintList(ColorStateList.valueOf(iconColor));
        symbol.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24)); iconParams.rightMargin = dp(16);
        row.addView(symbol, iconParams);
        LinearLayout labels = column(); labels.addView(text(title, 16, TEXT)); labels.addView(text(description, 13, MUTED));
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        android.util.TypedValue out = new android.util.TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackground, out, true);
        row.setBackgroundResource(out.resourceId); row.setOnClickListener(action); row.setFocusable(true);
        return row;
    }
    private View settingSwitch(String title, String description, String key, boolean defaultValue,
            android.widget.CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = row();
        row.setPadding(dp(16), dp(8), dp(12), dp(8));
        row.setMinimumHeight(dp(72));
        LinearLayout labels = column();
        labels.addView(text(title, 16, TEXT));
        labels.addView(text(description, 12, MUTED));
        row.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
        MaterialSwitch toggle = new MaterialSwitch(this);
        toggle.setContentDescription(title + "，" + description);
        toggle.setChecked(preferences.getBoolean(key, defaultValue));
        toggle.setOnCheckedChangeListener(listener);
        row.addView(toggle);
        row.setOnClickListener(v -> toggle.setChecked(!toggle.isChecked()));
        return row;
    }

    private LinearLayout emptyState(int icon, String title, String description) {
        LinearLayout state = column(); state.setGravity(Gravity.CENTER);
        state.setPadding(dp(16), dp(12), dp(16), dp(12));
        android.widget.ImageView image = new android.widget.ImageView(this);
        image.setImageResource(icon); image.setImageTintList(ColorStateList.valueOf(MUTED));
        image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        state.addView(image, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView heading = text(title, 16, TEXT); heading.setGravity(Gravity.CENTER);
        heading.setPadding(0, dp(12), 0, dp(4)); state.addView(heading);
        TextView detail = text(description, 12, MUTED); detail.setGravity(Gravity.CENTER); state.addView(detail);
        return state;
    }
    private void addEqual(LinearLayout row, View child) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.leftMargin = dp(2); params.rightMargin = dp(2); row.addView(child, params);
    }
    private Spinner spinner() { return new Spinner(this, Spinner.MODE_DROPDOWN); }
    private void addLabeledSpinner(LinearLayout row, String label, Spinner spinner) {
        LinearLayout group = column(); group.addView(text(label, 11, MUTED)); group.addView(spinner, new LinearLayout.LayoutParams(-1, dp(44)));
        row.addView(group, new LinearLayout.LayoutParams(0, -2, 1));
    }
    private void setSpinner(Spinner spinner, List<String> labels) {
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
    }

    private void applyInsets(Window window, final View content) {
        window.setStatusBarColor(NAVY);
        window.setNavigationBarColor(NAVY);
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            WindowInsetsController controller = window.getInsetsController();
            int light = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES ? 0
                    : WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            if (controller != null) controller.setSystemBarsAppearance(light,
                    WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
        } else {
            boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                    | (dark ? 0 : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR));
        }
        final int left = content.getPaddingLeft(), top = content.getPaddingTop();
        final int right = content.getPaddingRight(), bottom = content.getPaddingBottom();
        content.setOnApplyWindowInsetsListener((view, insets) -> {
            int l, t, r, b;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
                l = bars.left; t = bars.top; r = bars.right; b = bars.bottom;
            } else {
                l = insets.getSystemWindowInsetLeft(); t = insets.getSystemWindowInsetTop();
                r = insets.getSystemWindowInsetRight(); b = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(left + l, top + t, right + r, bottom + b);
            // The root owns all insets; avoid Material navigation applying them twice.
            if (Build.VERSION.SDK_INT >= 30) return WindowInsets.CONSUMED;
            WindowInsets consumed = insets.consumeSystemWindowInsets();
            if (Build.VERSION.SDK_INT >= 28) consumed = consumed.consumeDisplayCutout();
            return consumed;
        });
        content.requestApplyInsets();
    }

    private final class NestedListView extends ListView {
        private float startTouchY;
        private float lastTouchY;
        private float pendingEdgeScroll;
        private boolean passingToPage;
        NestedListView(Context context) { super(context); }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            android.view.ViewParent parent = getParent();
            if (parent != null) {
                int action = event.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    startTouchY = lastTouchY = event.getRawY();
                    pendingEdgeScroll = 0;
                    passingToPage = false;
                    parent.requestDisallowInterceptTouchEvent(true);
                } else if (action == android.view.MotionEvent.ACTION_MOVE) {
                    float currentY = event.getRawY();
                    if (passingToPage) {
                        relayPageScroll(lastTouchY - currentY);
                        lastTouchY = currentY;
                        return true;
                    }
                    boolean contentDown = currentY < lastTouchY;
                    boolean canScroll = canScrollVertically(contentDown ? 1 : -1);
                    if (canScroll) pendingEdgeScroll = 0;
                    else pendingEdgeScroll += lastTouchY - currentY;
                    if (!canScroll && Math.abs(currentY - startTouchY) > dp(8)) {
                        passingToPage = true;
                        relayPageScroll(pendingEdgeScroll);
                        pendingEdgeScroll = 0;
                        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                        cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        lastTouchY = currentY;
                        return true;
                    }
                    parent.requestDisallowInterceptTouchEvent(true);
                    lastTouchY = currentY;
                } else if (action == android.view.MotionEvent.ACTION_UP
                        || action == android.view.MotionEvent.ACTION_CANCEL) {
                    boolean wasPassingToPage = passingToPage;
                    passingToPage = false;
                    pendingEdgeScroll = 0;
                    parent.requestDisallowInterceptTouchEvent(false);
                    if (wasPassingToPage) return true;
                }
            }
            return super.dispatchTouchEvent(event);
        }
    }

    private final class HeaderScrollView extends ScrollView {
        private final int heightPercent;
        private final int maxHeightDp;
        private float startTouchY;
        private float lastTouchY;
        private float pendingEdgeScroll;
        private boolean passingToPage;
        HeaderScrollView(Context context) { this(context, 38, 250); }
        HeaderScrollView(Context context, int heightPercent, int maxHeightDp) {
            super(context);
            this.heightPercent = heightPercent;
            this.maxHeightDp = maxHeightDp;
            setFillViewport(false);
        }
        @Override public boolean dispatchTouchEvent(android.view.MotionEvent event) {
            android.view.ViewParent parent = getParent();
            if (parent != null) {
                int action = event.getActionMasked();
                if (action == android.view.MotionEvent.ACTION_DOWN) {
                    startTouchY = lastTouchY = event.getRawY();
                    pendingEdgeScroll = 0;
                    passingToPage = false;
                    parent.requestDisallowInterceptTouchEvent(true);
                } else if (action == android.view.MotionEvent.ACTION_MOVE) {
                    float currentY = event.getRawY();
                    if (passingToPage) {
                        relayPageScroll(lastTouchY - currentY);
                        lastTouchY = currentY;
                        return true;
                    }
                    boolean contentDown = currentY < lastTouchY;
                    boolean canScroll = canScrollVertically(contentDown ? 1 : -1);
                    if (canScroll) pendingEdgeScroll = 0;
                    else pendingEdgeScroll += lastTouchY - currentY;
                    if (!canScroll && Math.abs(currentY - startTouchY) > dp(8)) {
                        passingToPage = true;
                        relayPageScroll(pendingEdgeScroll);
                        pendingEdgeScroll = 0;
                        android.view.MotionEvent cancel = android.view.MotionEvent.obtain(event);
                        cancel.setAction(android.view.MotionEvent.ACTION_CANCEL);
                        super.dispatchTouchEvent(cancel);
                        cancel.recycle();
                        lastTouchY = currentY;
                        return true;
                    }
                    parent.requestDisallowInterceptTouchEvent(true);
                    lastTouchY = currentY;
                } else if (action == android.view.MotionEvent.ACTION_UP
                        || action == android.view.MotionEvent.ACTION_CANCEL) {
                    boolean wasPassingToPage = passingToPage;
                    passingToPage = false;
                    pendingEdgeScroll = 0;
                    parent.requestDisallowInterceptTouchEvent(false);
                    if (wasPassingToPage) return true;
                }
            }
            return super.dispatchTouchEvent(event);
        }
        @Override protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int available = View.MeasureSpec.getSize(heightMeasureSpec);
            int limit = Math.min(dp(maxHeightDp), Math.max(dp(80), available * heightPercent / 100));
            super.onMeasure(widthMeasureSpec, View.MeasureSpec.makeMeasureSpec(limit, View.MeasureSpec.AT_MOST));
        }
    }

    private final class MessageAdapter extends BaseAdapter {
        private List<Core.Message> items = Collections.emptyList();
        void setItems(List<Core.Message> values) { items = values; notifyDataSetChanged(); }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Row holder;
            if (recycled == null) { holder = new Row(); recycled = holder.container; recycled.setTag(holder); }
            else holder = (Row) recycled.getTag();
            Core.Message message = items.get(position);
            holder.copy.setVisibility(View.GONE);
            holder.container.setOnClickListener(v -> showMessage(message));
            holder.first.setText((position + 1) + "  " + (message.method.isEmpty() ? "（未知方法）" : preview(message.method, 120)) + " · " + typeName(message.type));
            holder.second.setText("连接 " + message.connection + " · flow=" + message.flow + " · 条目 " + (message.entryIndex + 1)
                    + " / 帧 " + (message.messageIndex + 1) + "\n" + message.raw.length + " 字节 · 好友 " + message.friends.size() + " · " + preview(message.timestamp, 100));
            return recycled;
        }
    }

    private final class FriendAdapter extends BaseAdapter {
        private List<Core.Friend> items = Collections.emptyList();
        void setItems(List<Core.Friend> values) { items = values; notifyDataSetChanged(); }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Row holder;
            if (recycled == null) { holder = new Row(); recycled = holder.container; recycled.setTag(holder); }
            else holder = (Row) recycled.getTag();
            Core.Friend friend = items.get(position);
            holder.selection.setVisibility(View.GONE);
            holder.copy.setVisibility(View.VISIBLE);
            holder.copy.setContentDescription("复制 GID " + friend.id);
            holder.copy.setOnClickListener(v -> store.copyIds(Collections.singletonList(friend.id), ","));
            holder.container.setOnClickListener(v -> showFriend(friend));
            holder.first.setText(friend.id);
            holder.first.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            holder.second.setText(preview(friend.nickname, 80) + " · 等级 " + friend.level
                    + "\n连接 " + friend.connection + " · 帧 " + (friend.messageIndex + 1) + " · " + preview(friend.method, 60));
            return recycled;
        }
    }

    private final class HistoryAdapter extends BaseAdapter {
        private List<HistoryStore.Record> items = Collections.emptyList();
        void setItems(List<HistoryStore.Record> values) { items = values; notifyDataSetChanged(); }
        @Override public int getCount() { return items.size(); }
        @Override public Object getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }
        @Override public View getView(int position, View recycled, ViewGroup parent) {
            Row holder;
            if (recycled == null) { holder = new Row(); recycled = holder.container; recycled.setTag(holder); }
            else holder = (Row) recycled.getTag();
            HistoryStore.Record record = items.get(position);
            // ListView item callbacks are blocked by focusable row controls. Bind
            // directly to the card and forward child long presses to the same action.
            holder.container.setOnClickListener(v -> {
                if (historySelectionMode) toggleHistorySelection(record.id);
                else showHistory(record);
            });
            View.OnLongClickListener selectOnLongPress = v -> {
                beginHistorySelectionMode(record.id);
                return true; // Consume the gesture; releasing must not click/copy/toggle.
            };
            holder.container.setOnLongClickListener(selectOnLongPress);
            holder.copy.setOnLongClickListener(selectOnLongPress);
            holder.selection.setOnLongClickListener(selectOnLongPress);
            holder.copy.setTooltipText(null); // Long press selects the row, not a tooltip.
            holder.first.setText(record.ids.size() + " 个 GID");
            holder.second.setText(formatTime(record.createdAt) + "\n" + record.source
                    + (historySelectionMode ? " · 点击切换选择" : " · 点击查看，长按勾选"));
            holder.container.setContentDescription(historySelectionMode
                    ? "历史记录，" + record.ids.size() + " 个 GID，"
                        + (selectedHistoryIds.contains(record.id) ? "已选中" : "未选中") + "，点按切换选择"
                    : "历史记录，" + record.ids.size() + " 个 GID，点按查看，长按进入勾选模式");
            holder.copy.setContentDescription("复制这条历史的全部 GID");
            holder.copy.setVisibility(historySelectionMode ? View.GONE : View.VISIBLE);
            holder.copy.setOnClickListener(v -> store.copyIds(record.ids, store.newline ? "\n" : ","));
            holder.selection.setVisibility(historySelectionMode ? View.VISIBLE : View.GONE);
            holder.selection.setContentDescription("选择 " + record.ids.size() + " 个 GID 的历史记录");
            holder.selection.setOnCheckedChangeListener(null);
            holder.selection.setChecked(selectedHistoryIds.contains(record.id));
            holder.selection.setEnabled(!store.historyLoading && store.historyMutations == 0 && store.historyError == null);
            holder.selection.setOnCheckedChangeListener((button, checked) -> {
                if (checked != selectedHistoryIds.contains(record.id)) toggleHistorySelection(record.id);
            });
            return recycled;
        }
    }

    private final class Row {
        final LinearLayout container = row();
        final TextView first = text("", 16, TEXT);
        final TextView second = text("", 12, MUTED);
        final MaterialCheckBox selection = new MaterialCheckBox(MainActivity.this);
        final MaterialButton copy = iconButton(R.drawable.ic_content_copy, "复制 GID", null);
        Row() {
            container.setPadding(dp(16), dp(12), dp(8), dp(12));
            container.setMinimumHeight(dp(88));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(PANEL); shape.setCornerRadius(dp(16));
            container.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(TEAL, 31)), shape, null));
            first.setMaxLines(2); second.setMaxLines(3);
            second.setPadding(0, dp(4), 0, 0);
            LinearLayout labels = column(); labels.addView(first); labels.addView(second);
            container.addView(labels, new LinearLayout.LayoutParams(0, -2, 1));
            selection.setVisibility(View.GONE);
            selection.setMinWidth(dp(48));
            selection.setMinHeight(dp(48));
            container.addView(selection, new LinearLayout.LayoutParams(dp(48), dp(48)));
            container.addView(copy);
            container.setFocusable(true);
        }
    }

    private static final class Filter {
        final int connection, flow, type;
        final String method;
        Filter() { this(-1, ALL_FLOW, -1, null); }
        Filter(int connection, int flow, int type, String method) {
            this.connection = connection; this.flow = flow; this.type = type; this.method = method;
        }
        boolean accepts(Core.Message message) {
            return (connection < 0 || message.connection == connection) && (flow == ALL_FLOW || message.flow == flow)
                    && (type < 0 || message.type == type) && (method == null || method.equals(message.method));
        }
        boolean equalsFilter(Filter other) {
            return other != null && connection == other.connection && flow == other.flow && type == other.type
                    && (method == null ? other.method == null : method.equals(other.method));
        }
    }

    /** Immutable derived view; constructed by the worker, never sorting Core's source list. */
    private static final class Model {
        final Core.Result result;
        final boolean harSource;
        SourceFile sourceFile;
        final ImportStatus importStatus;
        final List<Core.Message> messages;
        final List<Core.Friend> occurrences;
        final List<Core.Friend> unique;
        final List<Integer> connections;
        final List<String> methods;
        final Map<String, Core.Message> sources;
        final int requests, responses, pushes, unknown;
        final long bytes;
        Model(Core.Result result, Job job, boolean harSource) throws IOException {
            this(result, job, harSource, null);
        }
        Model(Core.Result result, Job job, boolean harSource, SourceFile sourceFile) throws IOException {
            this.result = result;
            this.harSource = harSource;
            this.sourceFile = sourceFile;
            messages = Collections.unmodifiableList(new ArrayList<>(result.messages));
            job.check();
            unique = Collections.unmodifiableList(Core.uniqueFriends(result.friends));
            importStatus = new ImportStatus(unique.size(), !result.latestWssCode.isEmpty(), sourceFile != null,
                    sourceFile != null && sourceFile.deleteSupported);
            ArrayList<Core.Friend> sorted = new ArrayList<>(result.friends);
            Collections.sort(sorted, new Comparator<Core.Friend>() {
                @Override public int compare(Core.Friend a, Core.Friend b) {
                    int level = b.level.compareTo(a.level);
                    return level != 0 ? level : a.id.compareTo(b.id);
                }
            });
            occurrences = Collections.unmodifiableList(sorted);
            TreeSet<Integer> connectionSet = new TreeSet<>();
            TreeSet<String> methodSet = new TreeSet<>();
            HashMap<String, Core.Message> sourceMap = new HashMap<>();
            int req = 0, res = 0, push = 0, other = 0;
            long total = 0;
            for (int index = 0; index < messages.size(); index++) {
                if ((index & 255) == 0) job.check();
                Core.Message message = messages.get(index);
                connectionSet.add(message.connection); methodSet.add(message.method);
                sourceMap.put(sourceKey(message.connection, message.entryIndex, message.messageIndex), message);
                total += message.raw.length;
                if (message.type == 1) req++; else if (message.type == 2) res++; else if (message.type == 3) push++; else other++;
            }
            job.check();
            connections = Collections.unmodifiableList(new ArrayList<>(connectionSet));
            methods = Collections.unmodifiableList(new ArrayList<>(methodSet));
            sources = Collections.unmodifiableMap(sourceMap);
            requests = req; responses = res; pushes = push; unknown = other; bytes = total;
        }
    }

    private static final class ExportSpec {
        final boolean ids;
        final List<Core.Message> messages;
        final List<Core.Friend> friends;
        final List<String> historyIds;
        final String separator;
        private ExportSpec(boolean ids, List<Core.Message> messages, List<Core.Friend> friends, String separator) {
            this(ids, messages, friends, null, separator);
        }
        private ExportSpec(boolean ids, List<Core.Message> messages, List<Core.Friend> friends, List<String> historyIds, String separator) {
            this.ids = ids; this.messages = messages; this.friends = friends; this.historyIds = historyIds; this.separator = separator;
        }
        static ExportSpec history(List<String> ids, String separator) {
            return new ExportSpec(true, Collections.<Core.Message>emptyList(), Collections.<Core.Friend>emptyList(), ids, separator);
        }
        int idCount() { return historyIds == null ? friends.size() : historyIds.size(); }
        static ExportSpec messages(List<Core.Message> messages) {
            return new ExportSpec(false, messages, Collections.<Core.Friend>emptyList(), "");
        }
        static ExportSpec ids(List<Core.Friend> friends, String separator) {
            return new ExportSpec(true, Collections.<Core.Message>emptyList(), friends, separator);
        }
    }

    private static final class CopySpec {
        final Core.Message message;
        final int mode;
        final List<Core.Friend> friends;
        final String separator;
        final int limit;
        private CopySpec(Core.Message message, int mode, List<Core.Friend> friends, String separator, int limit) {
            this.message = message; this.mode = mode; this.friends = friends; this.separator = separator; this.limit = limit;
        }
        static CopySpec message(Core.Message message, int mode) { return new CopySpec(message, mode, null, null, 0); }
        static CopySpec ids(List<Core.Friend> friends, String separator, int limit) { return new CopySpec(null, 0, friends, separator, limit); }
    }

    /** Only in-memory URI/name/fingerprint; none of these fields enter history or Bundle. */
    private static final class SourceFile {
        final Uri uri;
        final String name;
        final boolean deleteSupported;
        byte[] fingerprint;
        String cleanupMessage = "";
        SourceFile(Uri uri, String name, boolean deleteSupported) {
            this.uri = uri;
            this.name = name;
            this.deleteSupported = deleteSupported;
        }
    }

    private static final class DuplicateImport {
        final SourceFile file;
        final boolean shared;
        DuplicateImport(SourceFile file, boolean shared) { this.file = file; this.shared = shared; }
    }

    private interface Work { Outcome run(Job job) throws Exception; }
    private static final class Outcome {
        final Model model;
        final String message;
        final String source;
        final DuplicateImport duplicate;
        Outcome(Model model, String message) { this(model, message, null); }
        Outcome(Model model, String message, String source) { this(model, message, source, null); }
        Outcome(Model model, String message, String source, DuplicateImport duplicate) {
            this.model = model; this.message = message; this.source = source; this.duplicate = duplicate;
        }
    }
    private static final class SourceChangedException extends IOException { }
    private static final class HistoryChangedException extends IOException {
        final ImportStatus.History history;
        HistoryChangedException(ImportStatus.History history) { this.history = history; }
    }
    private static final class ClipboardLimitException extends IOException { }

    private static final class Job {
        final boolean export;
        final String label;
        boolean cancellable = true;
        volatile boolean cancelled;
        volatile Closeable resource;
        volatile Future<?> future;
        Job(boolean export, String label) { this.export = export; this.label = label; }
        void check() throws InterruptedIOException {
            if (cancelled || Thread.currentThread().isInterrupted()) throw new InterruptedIOException("cancelled");
        }
        void bind(Closeable value) throws IOException { resource = value; check(); }
        void cancel() {
            cancelled = true;
            Future<?> task = future;
            if (task != null) task.cancel(true);
            final Closeable value = resource;
            if (value != null) {
                // Closing a provider may block: never close it on the main thread.
                Thread closer = new Thread(new Runnable() {
                    @Override public void run() { try { value.close(); } catch (Exception ignored) { } }
                }, "friendhar-cancel-close");
                closer.setDaemon(true);
                closer.start();
            }
        }
    }

    private static final class ShareRequest {
        static final int MAX_FILES = 16;
        final List<Uri> uris;
        final String text;
        final ImportText.Kind kind;
        int selected;
        ShareRequest(List<Uri> uris) {
            this.uris = Collections.unmodifiableList(new ArrayList<>(uris));
            this.text = "";
            this.kind = ImportText.Kind.EMPTY;
        }
        ShareRequest(String text, ImportText.Kind kind) {
            this.uris = Collections.emptyList();
            this.text = text;
            this.kind = kind;
        }
    }

    /** Retained work owner. Holds only application Context and a weak Activity observer. */
    private static final class Store {
        private static final int CLIPBOARD_CHARS = 240000;
        private static final int HEX_PAGE_BYTES = 2048;
        private static final int TEXT_PAGE_CHARS = 12000;
        final Context context;
        final ExecutorService worker = Executors.newSingleThreadExecutor();
        final Handler main = new Handler(Looper.getMainLooper());
        java.lang.ref.WeakReference<MainActivity> observer = new java.lang.ref.WeakReference<>(null);
        volatile boolean closed;
        volatile Job active;
        Runnable pendingSensitiveClipboardClear;
        volatile int filterVersion;
        volatile int detailVersion;
        Future<?> filterFuture;
        Future<?> detailFuture;
        Model model;
        Filter filter = new Filter();
        List<Core.Message> filtered = Collections.emptyList();
        boolean filterRunning;
        boolean pickerOpen;
        ExportSpec pendingExport;
        ShareRequest pendingShare;
        DuplicateImport pendingDuplicate;
        final Map<String, String> importedFiles = new HashMap<>();
        int tab = 1;
        int destination = NAV_HOME;
        boolean inputExpanded = true;
        String draft = "";
        final HistoryStore history;
        List<HistoryStore.Record> historyRecords = Collections.emptyList();
        boolean historyLoading;
        int historyMutations;
        String historyError;
        boolean dedup = true;
        boolean newline;
        boolean error;
        String feedback = "选择 HAR 文件或粘贴完整 HEX 开始；文件内容只在本机处理。";
        String busyLabel = "";
        String notification;
        Core.Message detailMessage;
        int detailMode;
        int detailPage;
        int detailPages = 1;
        boolean detailLoading;
        String detailText = "";
        String detailRange = "";
        Core.Message cachedMessage;
        int cachedMode = -1;
        String cachedDescription;
        Store(Context context) {
            this.context = context.getApplicationContext();
            history = new HistoryStore(new java.io.File(this.context.getFilesDir(), "extraction-history"));
            refreshHistory();
        }

        void refreshHistory() {
            if (closed) return;
            historyLoading = true; changed();
            worker.submit(() -> {
                try {
                    final List<HistoryStore.Record> records = history.load();
                    post(() -> { historyRecords = records; syncCurrentHistory(); historyLoading = false; historyError = null; changed(); });
                } catch (Exception failure) {
                    post(() -> { historyLoading = false; historyError = "历史暂不可读取，原文件已保留。当前解析和导出仍可使用。"; changed(); });
                }
            });
        }

        void remember(final Model accepted, final String source) {
            if (closed || source == null || accepted.unique.isEmpty()) return;
            worker.submit(() -> {
                try {
                    ArrayList<String> ids = new ArrayList<>(accepted.unique.size());
                    for (Core.Friend friend : accepted.unique) ids.add(friend.id);
                    final HistoryStore.Record saved = history.add(source, ids);
                    // A refresh failure does not turn a completed atomic commit into a failed save.
                    List<HistoryStore.Record> loaded;
                    try { loaded = history.load(); } catch (IOException refreshFailure) { loaded = null; }
                    final List<HistoryStore.Record> records = loaded;
                    post(() -> {
                        accepted.importStatus.historySaved(saved.id);
                        if (accepted.sourceFile != null)
                            importedFiles.put(ImportFingerprint.key(accepted.sourceFile.fingerprint), saved.id);
                        if (records != null) { historyRecords = records; syncCurrentHistory(); }
                        historyLoading = false;
                        historyError = records == null ? "本次 GID 已保存，但历史列表暂未刷新，请稍后重试。" : null;
                        changed();
                    });
                } catch (Exception failure) {
                    post(() -> {
                        accepted.importStatus.historyFailed();
                        historyLoading = false;
                        historyError = "本次历史保存失败，当前结果仍可复制和导出，原历史文件已保留。";
                        notification = historyError; changed();
                    });
                }
            });
        }

        void syncCurrentHistory() {
            if (model == null || model.importStatus.history != ImportStatus.History.SAVED) return;
            for (HistoryStore.Record record : historyRecords)
                if (record.id.equals(model.importStatus.historyId)) return;
            model.importStatus.historyRemoved();
        }

        HistoryStore.Record duplicateHistory(SourceFile file) {
            String id = importedFiles.get(ImportFingerprint.key(file.fingerprint));
            if (id != null) for (HistoryStore.Record record : historyRecords) if (record.id.equals(id)) return record;
            return null;
        }

        void deleteHistory(final String id) {
            if (closed) return;
            historyMutations++; changed();
            worker.submit(() -> {
                try {
                    history.delete(id);
                    final List<HistoryStore.Record> records = history.load();
                    post(() -> { historyMutations--; historyRecords = records; syncCurrentHistory(); historyError = null; notification = "已删除这条历史"; changed(); });
                } catch (Exception failure) {
                    post(() -> { historyMutations--; historyError = "历史删除失败，请刷新列表核对。当前解析结果仍可使用。"; notification = historyError; changed(); });
                }
            });
        }

        void deleteHistoryRecords(List<String> ids) {
            if (closed || ids == null || ids.isEmpty()) return;
            final ArrayList<String> requested = new ArrayList<String>(ids);
            historyMutations++; changed();
            worker.submit(() -> {
                final int deleted;
                try {
                    deleted = history.deleteAll(requested);
                } catch (Exception failure) {
                    post(() -> {
                        historyMutations--;
                        historyError = "批量删除未能确认，请刷新历史核对；本应用不会自动重试。";
                        notification = historyError; changed();
                    });
                    return;
                }
                List<HistoryStore.Record> loaded = null;
                try { loaded = history.load(); } catch (Exception refreshFailure) { /* the atomic delete already committed */ }
                final List<HistoryStore.Record> records = loaded;
                post(() -> {
                    historyMutations--;
                    if (records != null) { historyRecords = records; syncCurrentHistory(); historyError = null; }
                    else historyError = "批量删除已提交，但历史列表刷新失败，请重新打开历史记录核对。";
                    notification = records != null ? "已批量删除 " + deleted + " 条历史记录"
                            : "批量删除已提交，但历史列表刷新失败，请重新打开历史记录核对。";
                    MainActivity activity = observer.get();
                    if (activity != null) {
                        activity.historySelectionMode = false;
                        activity.selectedHistoryIds.clear();
                    }
                    changed();
                });
            });
        }

        void clearHistory() {
            if (closed) return;
            historyMutations++; changed();
            worker.submit(() -> {
                try {
                    history.clear();
                    final List<HistoryStore.Record> records = history.load();
                    post(() -> { historyMutations--; historyRecords = records; syncCurrentHistory(); historyError = null; notification = "历史记录已清理"; changed(); });
                } catch (Exception failure) {
                    post(() -> { historyMutations--; historyError = "历史清理失败，请刷新列表核对。当前解析结果仍可使用。"; notification = historyError; changed(); });
                }
            });
        }

        void cancelSensitiveClipboardClear() {
            Runnable pending = pendingSensitiveClipboardClear;
            pendingSensitiveClipboardClear = null;
            if (pending != null) main.removeCallbacks(pending);
        }

        boolean copySensitiveCode(String code, boolean autoClear) {
            if (code == null || code.isEmpty()) return false;
            cancelSensitiveClipboardClear();
            ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard == null) return false;
            final String label = "friendhar-sensitive-" + UUID.randomUUID().toString();
            final byte[] fingerprint = SecurityDisplay.fingerprint(code);
            try {
                ClipData clip = ClipData.newPlainText(label, code);
                PersistableBundle extras = new PersistableBundle();
                extras.putBoolean("android.content.extra.IS_SENSITIVE", true);
                clip.getDescription().setExtras(extras);
                clipboard.setPrimaryClip(clip);
                if (autoClear) {
                    pendingSensitiveClipboardClear = new Runnable() {
                        @Override public void run() {
                            if (pendingSensitiveClipboardClear != this) return;
                            pendingSensitiveClipboardClear = null;
                            try {
                                ClipData current = clipboard.getPrimaryClip();
                                CharSequence currentLabel = current == null ? null : current.getDescription().getLabel();
                                CharSequence currentText = current == null || current.getItemCount() != 1
                                        ? null : current.getItemAt(0).getText();
                                if (SecurityDisplay.ownsClipboard(label, fingerprint, currentLabel, currentText)) {
                                    if (Build.VERSION.SDK_INT >= 28) clipboard.clearPrimaryClip();
                                    else clipboard.setPrimaryClip(ClipData.newPlainText("", ""));
                                }
                            } catch (RuntimeException ignored) { /* Clipboard is system-owned and best-effort. */ }
                        }
                    };
                    main.postDelayed(pendingSensitiveClipboardClear, 60_000L);
                }
                return true;
            } catch (RuntimeException failure) {
                cancelSensitiveClipboardClear();
                return false;
            }
        }

        void copyIds(final List<String> ids, final String separator) {
            if (ids.isEmpty()) { report("没有可复制的 GID", false); return; }
            start("正在准备完整复制内容", false, job -> {
                StringBuilder value = new StringBuilder(Math.min(CLIPBOARD_CHARS, ids.size() * 12));
                for (int index = 0; index < ids.size(); index++) {
                    if ((index & 255) == 0) job.check();
                    if (index > 0) value.append(separator);
                    value.append(ids.get(index));
                    if (value.length() > CLIPBOARD_CHARS) throw new ClipboardLimitException();
                }
                ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                if (clipboard == null) throw new IOException("clipboard unavailable");
                ClipData clip = ClipData.newPlainText("GID", value.toString());
                if (Build.VERSION.SDK_INT >= 33) {
                    PersistableBundle extras = new PersistableBundle(); extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
                    clip.getDescription().setExtras(extras);
                }
                job.check(); clipboard.setPrimaryClip(clip);
                return new Outcome(null, ids.size() == 1 ? "GID 已复制" : "已复制 " + ids.size() + " 个 GID");
            });
        }

        void appendLicenseFile(StringBuilder text, String prefix, String[] files) throws IOException {
            if (files == null) return;
            for (String file : files) {
                if (file.endsWith("/")) continue;
                String path = prefix + "/" + file;
                String[] nested = context.getAssets().list(path);
                if (nested != null && nested.length > 0) {
                    text.append("\n—— ").append(path).append("/ ——\n");
                    appendLicenseFile(text, path, nested);
                } else {
                    text.append("\n—— ").append(path).append(" ——\n");
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open(path), StandardCharsets.UTF_8))) {
                        String line; int size = 0;
                        while ((line = reader.readLine()) != null && size < 240000) { text.append(line).append('\n'); size += line.length(); }
                    }
                }
            }
        }

        void loadLicenses() {
            if (closed) return;
            worker.submit(() -> {
                StringBuilder text = new StringBuilder("本应用使用 Google Material Components、AndroidX 与 Kotlin 运行时。\n图标采用 Material Symbols Rounded。\n\n");
                try {
                    String[] files = context.getAssets().list("licenses");
                    appendLicenseFile(text, "licenses", files);
                } catch (IOException failure) { text.append("完整许可随源码包提供。"); }
                final String result = text.toString();
                post(() -> { MainActivity activity = observer.get(); if (activity != null) activity.showSelectable("开源许可", result); });
            });
        }

        void attach(MainActivity activity) { observer = new java.lang.ref.WeakReference<>(activity); }
        void detach(MainActivity activity) { if (observer.get() == activity) observer.clear(); }
        void changed() {
            if (closed) return;
            MainActivity activity = observer.get();
            if (activity != null) activity.render();
        }
        void post(final Runnable action) {
            if (closed) return;
            main.post(new Runnable() {
                @Override public void run() { if (!closed) action.run(); }
            });
        }
        String takeNotice() { String value = notification; notification = null; return value; }
        void report(String value, boolean failed) { feedback = value; error = failed; notification = value; changed(); }

        void importSharedFile(final Uri uri) { importFile(uri, true, null); }
        void importHar(final Uri uri) { importFile(uri, false, null); }

        SourceFile describeSource(Uri uri, Job job) throws IOException {
            job.check();
            if (uri == null || !"content".equals(uri.getScheme())) throw new SecurityException("content URI required");
            String name = null;
            boolean document = DocumentsContract.isDocumentUri(context, uri);
            boolean supportsDelete = false;
            try (Cursor cursor = context.getContentResolver().query(uri, document
                    ? new String[]{OpenableColumns.DISPLAY_NAME, DocumentsContract.Document.COLUMN_FLAGS}
                    : new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                if (cursor != null && cursor.moveToFirst()) {
                    int nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                    if (nameColumn >= 0 && !cursor.isNull(nameColumn)) name = cursor.getString(nameColumn);
                    int flagsColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_FLAGS);
                    if (flagsColumn >= 0 && !cursor.isNull(flagsColumn)) supportsDelete =
                            (cursor.getLong(flagsColumn) & DocumentsContract.Document.FLAG_SUPPORTS_DELETE) != 0;
                }
            } catch (RuntimeException metadataUnavailable) {
                // Missing metadata must not break parsing or imply deletion support.
            }
            boolean writeGranted = context.checkUriPermission(uri, android.os.Process.myPid(), android.os.Process.myUid(),
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED;
            job.check();
            String displayName = ImportFingerprint.safeDisplayName(name);
            boolean named = name != null && !name.trim().isEmpty() && !"所选文件".equals(displayName);
            return new SourceFile(uri, displayName, named && document && supportsDelete && writeGranted);
        }

        byte[] fingerprintSource(Uri uri, Job job) throws IOException {
            InputStream stream = context.getContentResolver().openInputStream(uri);
            if (stream == null) throw new IOException("no input");
            try (InputStream owned = stream) {
                job.bind(owned);
                byte[] fingerprint = ImportFingerprint.read(owned);
                job.check();
                return fingerprint;
            } finally { job.resource = null; }
        }

        void importFile(final Uri uri, final boolean shared, final byte[] confirmedFingerprint) {
            // Worker receives a snapshot: only main-thread accepted imports enter this session map.
            final Map<String, String> seen = new HashMap<>(importedFiles);
            if (model != null) model.importStatus.promptPending = false;
            pendingDuplicate = null;
            start("正在核对并读取" + (shared ? "分享文件" : " HAR 文件"), false, job -> {
                final SourceFile file = describeSource(uri, job);
                byte[] expected = confirmedFingerprint;
                if (expected == null && !seen.isEmpty()) {
                    expected = fingerprintSource(uri, job);
                    if (seen.containsKey(ImportFingerprint.key(expected))) {
                        file.fingerprint = expected;
                        return new Outcome(null, "这份文件在本次使用中已处理过，请选择查看结果或仍然导入。",
                                null, new DuplicateImport(file, shared));
                    }
                }
                MessageDigest digest;
                try { digest = MessageDigest.getInstance("SHA-256"); }
                catch (NoSuchAlgorithmException impossible) { throw new AssertionError(impossible); }
                InputStream stream = context.getContentResolver().openInputStream(uri);
                if (stream == null) throw new IOException("no input");
                Core.Result result;
                boolean har;
                try (DigestInputStream bytes = new DigestInputStream(stream, digest);
                        BufferedReader reader = new BufferedReader(ImportText.utf8Reader(bytes), 65536)) {
                    job.bind(bytes);
                    if (shared) {
                        ImportText.Parsed parsed = ImportText.readSharedFile(reader);
                        result = parsed.result;
                        har = parsed.har;
                    } else { result = Core.readHar(reader); har = true; }
                    job.check();
                } finally { job.resource = null; }
                file.fingerprint = digest.digest();
                if (expected != null && !ImportFingerprint.same(expected, file.fingerprint)) throw new SourceChangedException();
                Model parsed = new Model(result, job, har, file);
                return new Outcome(parsed, importSummary(parsed, !har), har ? "HAR" : "HEX");
            });
        }

        /** Invoked only by the explicit positive action of the current source confirmation. */
        void deleteSource(final Model expectedModel) {
            if (closed || active != null || pickerOpen || model != expectedModel || expectedModel.sourceFile == null
                    || pendingDuplicate != null || pendingShare != null || historyMutations > 0
                    || !expectedModel.importStatus.beginDelete()) return;
            final SourceFile file = expectedModel.sourceFile;
            final ImportStatus.History confirmedHistory = expectedModel.importStatus.history;
            final String confirmedRecord = expectedModel.importStatus.historyId;
            final Job job = new Job(false, "正在核对并删除已确认的源文件");
            job.cancellable = false;
            active = job; busyLabel = job.label; error = false; changed();
            job.future = worker.submit(() -> {
                ImportStatus.Cleanup result = ImportStatus.Cleanup.UNSUPPORTED;
                String message;
                ImportStatus.History historyUpdate = null;
                boolean providerCalled = false;
                try {
                    SourceFile fresh = describeSource(file.uri, job);
                    if (!fresh.deleteSupported) {
                        message = "未执行删除：来源不支持删除或写入授权已失效。源文件已保留，请到文件管理器清理。";
                    } else if (!file.name.equals(fresh.name) || !ImportFingerprint.same(file.fingerprint, fingerprintSource(file.uri, job))) {
                        result = ImportStatus.Cleanup.CHANGED;
                        message = "未执行删除：源文件内容已变化，请重新导入后再确认。";
                    } else {
                        if (confirmedHistory == ImportStatus.History.SAVED) {
                            List<HistoryStore.Record> records;
                            try { records = history.load(); }
                            catch (IOException unavailable) { throw new HistoryChangedException(ImportStatus.History.UNVERIFIED); }
                            boolean present = false;
                            for (HistoryStore.Record record : records)
                                if (record.id.equals(confirmedRecord)) { present = true; break; }
                            if (!present) throw new HistoryChangedException(ImportStatus.History.REMOVED);
                        }
                        // No cancellation or automatic retry after crossing the provider boundary.
                        providerCalled = true;
                        boolean deleted = DocumentsContract.deleteDocument(context.getContentResolver(), file.uri);
                        result = deleted ? ImportStatus.Cleanup.DELETED : ImportStatus.Cleanup.UNCONFIRMED;
                        message = deleted ? "源文件已删除；当前结果仍可使用。"
                                : "文件来源未确认删除成功。请到文件管理器核对，本应用不会自动重试。";
                    }
                } catch (HistoryChangedException changedHistory) {
                    result = ImportStatus.Cleanup.AVAILABLE;
                    historyUpdate = changedHistory.history;
                    message = "未执行删除：历史保存状态已变化或暂不可核对。请先复制或导出，再重新确认。";
                } catch (Exception failure) {
                    result = providerCalled ? ImportStatus.Cleanup.UNCONFIRMED : ImportStatus.Cleanup.UNSUPPORTED;
                    message = providerCalled ? "删除结果未能确认。请到文件管理器核对，本应用不会自动重试。"
                            : "未执行删除：无法读取或核对源文件。请到文件管理器检查文件和授权。";
                } catch (OutOfMemoryError memory) {
                    result = providerCalled ? ImportStatus.Cleanup.UNCONFIRMED : ImportStatus.Cleanup.UNSUPPORTED;
                    message = providerCalled ? "删除结果未能确认，请到文件管理器核对。"
                            : "未执行删除：可用内存不足，源文件已保留。";
                }
                final ImportStatus.Cleanup completed = result;
                final ImportStatus.History verifiedHistory = historyUpdate;
                final String notice = message;
                post(() -> {
                    if (active != job) return;
                    active = null;
                    expectedModel.importStatus.cleanup = completed;
                    if (verifiedHistory != null) {
                        expectedModel.importStatus.history = verifiedHistory;
                        if (verifiedHistory == ImportStatus.History.REMOVED) expectedModel.importStatus.historyId = null;
                    }
                    file.cleanupMessage = notice;
                    feedback = notice; notification = notice;
                    error = completed != ImportStatus.Cleanup.DELETED;
                    changed();
                });
            });
        }

        void importHex(final String input) {
            start("正在解析完整 HEX", false, new Work() {
                @Override public Outcome run(Job job) throws Exception {
                    job.check();
                    Model parsed = new Model(Core.readHex(input), job, false);
                    return new Outcome(parsed, importSummary(parsed, true), "HEX");
                }
            });
        }

        void importHarText(final String input) {
            start("正在解析 HAR 文本", false, job -> {
                job.check();
                Model parsed = new Model(Core.readHar(new java.io.StringReader(input)), job, true);
                job.check();
                return new Outcome(parsed, importSummary(parsed, false), "HAR");
            });
        }

        static String importSummary(Model model, boolean manual) {
            return ResultText.title(model.result, model.unique.size()) + "。"
                    + ResultText.explanation(model.result, model.harSource);
        }

        void start(final String label, boolean export, final Work work) {
            if (closed || active != null) return;
            final Job job = new Job(export, label);
            active = job; busyLabel = label; error = false;
            changed();
            job.future = worker.submit(new Runnable() {
                @Override public void run() {
                    try {
                        job.check();
                        final Outcome outcome = work.run(job);
                        job.check();
                        post(new Runnable() {
                            @Override public void run() {
                                if (active != job || job.cancelled) return;
                                active = null;
                                if (outcome.model != null) {
                                    cancelFilter(); closeDetail();
                                    model = outcome.model; filtered = model.messages; filter = new Filter();
                                    inputExpanded = !model.importStatus.useful();
                                    destination = NAV_HOME;
                                    if (model.sourceFile != null)
                                        importedFiles.put(ImportFingerprint.key(model.sourceFile.fingerprint), "");
                                    remember(model, outcome.source);
                                }
                                pendingDuplicate = outcome.duplicate;
                                feedback = outcome.message; error = false; notification = outcome.message;
                                changed();
                            }
                        });
                    } catch (final OutOfMemoryError memory) {
                        fail(job, "可用内存不足。请拆分文件、减少单帧大小或关闭其他应用后重试。", true);
                    } catch (final Exception failure) {
                        if (job.cancelled || failure instanceof InterruptedIOException || Thread.currentThread().isInterrupted()) {
                            fail(job, job.export ? "导出已取消；保存位置可能保留未完成 TXT，请在文件管理器检查。" : "任务已取消；保留原有解析结果。", false);
                        } else if (failure instanceof ClipboardLimitException) {
                            fail(job, "完整内容超过系统剪贴板安全大小。请使用 TXT 导出，内容不会截断。", true);
                        } else if (job.export) {
                            fail(job, "TXT 写入失败。请检查保存位置、剩余空间和授权；目标位置可能保留未完成文件，请重新导出。", true);
                        } else if ("正在准备完整复制内容".equals(job.label)) {
                            fail(job, "复制未完成：系统剪贴板暂不可用，或当前结构无法生成。请尝试完整 HEX 或 TXT 导出。", true);
                        } else {
                            fail(job, friendlyInputFailure(failure), true);
                        }
                    }
                }
            });
        }

        static String friendlyInputFailure(Exception failure) {
            // Translate typed errors and fixed validation messages; never surface provider / input text.
            if (failure instanceof SourceChangedException)
                return "文件内容在核对或确认后发生变化，本次未导入且未删除。请重新选择文件，原有结果已保留。";
            if (failure instanceof ImportText.InputException) {
                switch (((ImportText.InputException) failure).reason) {
                    case EMPTY: return "分享文件为空，请重新选择包含完整 HAR 或 HEX 的文件。";
                    case URL: return "分享文件中是链接，请导入完整 HAR JSON 或 HEX 文本。";
                    case TEXT_TOO_LARGE: return "分享的 HEX 文本超过 2097152 字符上限，请拆分报文；大 HAR 可直接分享文件。";
                }
            }
            if (failure instanceof Core.HarFormatException) {
                switch (((Core.HarFormatException) failure).reason) {
                    case MISSING_LOG: return "这是 JSON，但缺少 HAR 的 log 对象。请从捕获工具导出完整 HAR。";
                    case MISSING_ENTRIES: return "HAR 的 log 中缺少 entries 数组。请重新导出包含连接记录的 HAR。";
                    case INVALID_STRUCTURE: return "HAR 的 log / entries 类型或结构不符合格式，请重新导出完整 HAR。";
                    case JSON_SYNTAX: return "HAR 的 JSON 损坏或未完整导出，请重新选择完整文件。";
                }
            }
            if (failure instanceof java.nio.charset.CharacterCodingException)
                return "所选文件不是有效 UTF-8 文本，请导出 UTF-8 HAR JSON 或 HEX。";
            String reason = failure.getMessage();
            if ("HEX requires an even digit count".equals(reason)) return "HEX 位数为奇数。每个字节需要两位十六进制字符，请检查是否遗漏。";
            if ("Invalid HEX character".equals(reason)) return "HEX 包含非法字符。只保留 0–9、A–F、空白及合法的 0x 前缀。";
            if ("HEX input is empty".equals(reason)) return "HEX 为空，请输入一条完整报文。";
            if ("HEX prefix must be followed by digits".equals(reason)) return "0x 前缀后需要十六进制字符，请检查输入。";
            if ("Invalid HAR JSON; check that the complete file was selected".equals(reason)) return "HAR 的 JSON 结构损坏或文件不完整。请重新导出完整 HAR 后选择。";
            if (Arrays.asList("Truncated Protobuf varint", "Truncated Protobuf field", "Unterminated Protobuf varint").contains(reason))
                return "Protobuf 报文不完整，可能缺少字节。请使用完整的一条 HEX，不要把多个报文直接拼接。";
            if (Arrays.asList("Invalid Protobuf bounds", "Invalid Protobuf tag", "Invalid Protobuf field number", "Unsupported Protobuf wire type", "Protobuf varint exceeds uint64", "Protobuf length exceeds bounds").contains(reason))
                return "此内容不符合受支持的 Protobuf 数值字段结构。请确认输入的是完整原始负载，而不是 Base64 或 HTTP 文本。";
            if (Arrays.asList("HEX exceeds 16 MiB; split the input", "Frame exceeds 16 MiB").contains(reason))
                return "单条原始负载超过 16 MiB 上限，请在捕获工具中缩小单帧后重新导入。";
            if ("Retained messages exceed 64 MiB; split the HAR".equals(reason)) return "目标报文累计超过 64 MiB 上限，请按连接或时间范围拆分 HAR 后重试。";
            if (Arrays.asList("Message limit exceeded; split the HAR", "HAR entry limit exceeded; split the capture", "Target message limit exceeded; split the HAR", "Friend limit exceeded; split the HAR", "Protobuf field limit exceeded; split the message", "JSON nesting limit exceeded", "HAR metadata too long; check the input file", "JSON number too long").contains(reason))
                return "输入的记录数量、字段或结构深度超过安全上限。请按连接或时间范围拆分 HAR，或缩小单条报文。";
            if (failure instanceof SecurityException) return "无法访问所选文档。请重新使用系统文件选择器选择并授权。";
            return "处理失败：请检查文件授权、HAR / HEX 格式及大小限制（单帧 16 MiB、累计保留 64 MiB）。可拆分输入后重试。";
        }

        void fail(final Job job, final String value, final boolean failed) {
            post(new Runnable() {
                @Override public void run() {
                    if (active != job) return;
                    active = null; feedback = value; error = failed; notification = value; changed();
                }
            });
        }

        void cancelWork() {
            Job job = active;
            if (job != null && !job.cancellable) {
                report("正在等待文件来源完成已确认的删除，请到完成后核对结果。", false);
                return;
            }
            if (job != null) {
                active = null;
                job.cancel();
                feedback = job.export ? "已取消导出。保存位置可能保留未完成 TXT，请在文件管理器检查。" : "已取消任务；保留原有解析结果。";
                notification = feedback; error = false;
            }
            if (filterRunning) { cancelFilter(); filtered = model == null ? Collections.<Core.Message>emptyList() : model.messages; filter = new Filter(); }
            changed();
        }

        void cancelFilter() {
            filterVersion++;
            if (filterFuture != null) filterFuture.cancel(true);
            filterFuture = null; filterRunning = false;
        }

        void filterMessages(final Filter next) {
            if (closed || model == null) return;
            cancelFilter();
            final int version = filterVersion;
            final Model source = model;
            filter = next; filterRunning = true;
            changed();
            filterFuture = worker.submit(new Runnable() {
                @Override public void run() {
                    try {
                        ArrayList<Core.Message> matches = new ArrayList<>();
                        for (int index = 0; index < source.messages.size(); index++) {
                            if ((index & 255) == 0 && (closed || version != filterVersion || Thread.currentThread().isInterrupted())) return;
                            Core.Message message = source.messages.get(index);
                            if (next.accepts(message)) matches.add(message);
                        }
                        final List<Core.Message> ready = Collections.unmodifiableList(matches);
                        post(new Runnable() {
                            @Override public void run() {
                                if (source != model || version != filterVersion) return;
                                filtered = ready; filterRunning = false; filterFuture = null; changed();
                            }
                        });
                    } catch (OutOfMemoryError memory) {
                        post(new Runnable() {
                            @Override public void run() {
                                if (version != filterVersion) return;
                                filterRunning = false; filter = new Filter(); filtered = source.messages;
                                report("筛选所需内存不足，已恢复全部报文。", true);
                            }
                        });
                    }
                }
            });
        }

        void copy(final CopySpec spec) {
            start("正在准备完整复制内容", false, new Work() {
                @Override public Outcome run(Job job) throws Exception {
                    job.check();
                    String value;
                    String label;
                    if (spec.message != null) {
                        label = spec.mode == 2 ? "完整 HEX" : spec.mode == 0 ? "完整报文树" : "完整报文文本";
                        if (spec.mode == 2) {
                            if (spec.message.raw.length > CLIPBOARD_CHARS / 2) throw new ClipboardLimitException();
                            value = Core.hex(spec.message.raw);
                        } else value = Core.describe(spec.message.raw, spec.mode == 0);
                    } else {
                        value = Core.friendIds(spec.friends, spec.separator, spec.limit);
                        int count = spec.limit <= 0 ? spec.friends.size() : Math.min(spec.limit, spec.friends.size());
                        label = count + " 个 ID";
                    }
                    job.check();
                    if (value.length() > CLIPBOARD_CHARS) throw new ClipboardLimitException();
                    ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
                    if (clipboard == null) throw new IOException("clipboard unavailable");
                    ClipData clip = ClipData.newPlainText("好友离线解析", value);
                    if (Build.VERSION.SDK_INT >= 33) {
                        PersistableBundle extras = new PersistableBundle();
                        extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
                        clip.getDescription().setExtras(extras);
                    }
                    job.check();
                    clipboard.setPrimaryClip(clip);
                    return new Outcome(null, "已复制" + label + "，共 " + value.length() + " 字符；未截断。");
                }
            });
        }

        void export(final Uri uri, final ExportSpec spec) {
            start("正在完整写入 TXT", true, new Work() {
                @Override public Outcome run(Job job) throws Exception {
                    job.check();
                    OutputStream stream = context.getContentResolver().openOutputStream(uri, "wt");
                    if (stream == null) throw new IOException("no output");
                    try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(stream, StandardCharsets.UTF_8), 32768)) {
                        job.bind(stream);
                        if (spec.ids) writeIds(writer, spec, job);
                        else writeMessages(writer, spec.messages, job);
                        job.check();
                        writer.flush();
                    } finally { job.resource = null; }
                    return new Outcome(null, spec.ids ? "已完整导出 " + spec.idCount() + " 个 ID。" : "已完整导出 " + spec.messages.size() + " 条报文，所有 HEX 均未截断。");
                }
            });
        }

        static void writeIds(Writer writer, ExportSpec spec, Job job) throws IOException {
            for (int index = 0; index < spec.idCount(); index++) {
                if ((index & 127) == 0) job.check();
                if (index > 0) writer.write(spec.separator);
                writer.write(spec.historyIds == null ? spec.friends.get(index).id : spec.historyIds.get(index));
            }
        }

        static void writeMessages(Writer writer, List<Core.Message> messages, Job job) throws IOException {
            writer.write("好友离线解析 · 完整报文导出\nUTF-8；原始 HEX 不截断；报文保持当前筛选顺序。\n");
            writer.write("树中嵌套为启发式推断，未经确认；仅已验证好友响应具有已知字段语义。\n");
            writer.write("导出条数：" + messages.size() + "\n\n");
            for (int index = 0; index < messages.size(); index++) {
                job.check();
                Core.Message message = messages.get(index);
                writer.write("================ 报文 " + (index + 1) + " ================\n");
                writer.write(metadata(message, true));
                writer.write("\n\n[完整原始 HEX，连续大写，无省略]\n");
                writeHex(writer, message.raw, job);
                writer.write("\n\n[报文树：数值字段 / 推断嵌套]\n");
                writeDescription(writer, message.raw, true, job);
                writer.write("\n\n[报文文本：数值字段]\n");
                writeDescription(writer, message.raw, false, job);
                writer.write("\n\n");
            }
        }

        static void writeDescription(Writer writer, byte[] raw, boolean tree, Job job) throws IOException {
            job.check();
            String value;
            try { value = Core.describe(raw, tree); }
            catch (IOException | IllegalArgumentException unsupported) {
                job.check();
                value = "无法按有界 Protobuf 结构解读；请以上方完整原始 HEX 为准。";
            }
            job.check();
            for (int start = 0; start < value.length(); start += 8192) {
                job.check();
                writer.write(value, start, Math.min(8192, value.length() - start));
            }
        }

        static void writeHex(Writer writer, byte[] raw, Job job) throws IOException {
            final char[] digits = "0123456789ABCDEF".toCharArray();
            final char[] buffer = new char[8192];
            for (int start = 0; start < raw.length; start += buffer.length / 2) {
                job.check();
                int count = Math.min(buffer.length / 2, raw.length - start);
                for (int index = 0; index < count; index++) {
                    int value = raw[start + index] & 255;
                    buffer[index * 2] = digits[value >>> 4]; buffer[index * 2 + 1] = digits[value & 15];
                }
                writer.write(buffer, 0, count * 2);
            }
        }

        void requestDetail(final Core.Message message, final int mode, int requestedPage) {
            if (closed) return;
            detailVersion++;
            if (detailFuture != null) detailFuture.cancel(true);
            final int version = detailVersion;
            final int page = Math.max(0, requestedPage);
            final String cache = cachedMessage == message && cachedMode == mode ? cachedDescription : null;
            detailMessage = message; detailMode = mode; detailPage = page;
            detailLoading = true; detailText = "";
            changed();
            detailFuture = worker.submit(new Runnable() {
                @Override public void run() {
                    try {
                        if (closed || version != detailVersion || Thread.currentThread().isInterrupted()) return;
                        String description = null;
                        String display;
                        String range;
                        int pages;
                        int selected;
                        if (mode == 2) {
                            pages = Math.max(1, (message.raw.length + HEX_PAGE_BYTES - 1) / HEX_PAGE_BYTES);
                            selected = Math.min(page, pages - 1);
                            int start = selected * HEX_PAGE_BYTES;
                            int end = Math.min(message.raw.length, start + HEX_PAGE_BYTES);
                            display = hexPage(message.raw, start, end);
                            range = "字节 " + start + "–" + end + " / " + message.raw.length + "（偏移从 0 起）";
                        } else {
                            description = cache != null ? cache : Core.describe(message.raw, mode == 0);
                            pages = Math.max(1, (description.length() + TEXT_PAGE_CHARS - 1) / TEXT_PAGE_CHARS);
                            selected = Math.min(page, pages - 1);
                            int start = selected * TEXT_PAGE_CHARS;
                            int end = Math.min(description.length(), start + TEXT_PAGE_CHARS);
                            // Allow a repeated surrogate boundary rather than dropping a Unicode character.
                            if (start > 0 && Character.isLowSurrogate(description.charAt(start))) start--;
                            if (end < description.length() && end > 0 && Character.isHighSurrogate(description.charAt(end - 1))) end++;
                            display = description.substring(start, end);
                            range = "字符 " + start + "–" + end + " / " + description.length() + " · 复制/导出含全部页";
                        }
                        if (closed || version != detailVersion || Thread.currentThread().isInterrupted()) return;
                        final String ready = display;
                        final String readyRange = range;
                        final String readyDescription = description;
                        final int readyPages = pages;
                        final int readyPage = selected;
                        post(new Runnable() {
                            @Override public void run() {
                                if (version != detailVersion || detailMessage != message) return;
                                detailText = ready; detailRange = readyRange; detailPages = readyPages; detailPage = readyPage;
                                detailLoading = false; detailFuture = null;
                                cachedMessage = message; cachedMode = mode; cachedDescription = readyDescription;
                                changed();
                            }
                        });
                    } catch (Exception failure) {
                        detailFailure(version, message, "无法按 Protobuf 数值结构解读。可切换完整 HEX；原始字节仍可完整复制与导出。");
                    } catch (OutOfMemoryError memory) {
                        detailFailure(version, message, "结构视图所需内存不足，请切换分页 HEX 或直接导出 TXT。");
                    }
                }
            });
        }

        void detailFailure(final int version, final Core.Message message, final String value) {
            post(new Runnable() {
                @Override public void run() {
                    if (version != detailVersion || detailMessage != message) return;
                    detailText = value; detailRange = "原始字节保留完整";
                    detailPage = 0; detailPages = 1; detailLoading = false; detailFuture = null; changed();
                }
            });
        }

        static String hexPage(byte[] raw, int start, int end) {
            if (start == end) return "（空负载，0 字节）";
            char[] digits = "0123456789ABCDEF".toCharArray();
            StringBuilder text = new StringBuilder((end - start) * 4);
            for (int offset = start; offset < end; offset += 16) {
                for (int shift = 28; shift >= 0; shift -= 4) text.append(digits[(offset >>> shift) & 15]);
                text.append("  ");
                for (int index = offset; index < Math.min(end, offset + 16); index++) {
                    int value = raw[index] & 255;
                    text.append(digits[value >>> 4]).append(digits[value & 15]).append(' ');
                }
                text.append('\n');
            }
            return text.toString();
        }

        void closeDetail() {
            detailVersion++;
            if (detailFuture != null) detailFuture.cancel(true);
            detailFuture = null; detailMessage = null; detailLoading = false;
            detailText = ""; detailRange = "";
            cachedMessage = null; cachedDescription = null; cachedMode = -1;
        }

        void clear() {
            if (active != null && !active.cancellable) { report("源文件删除尚未返回结果，请等待完成后再清空。", false); return; }
            cancelWork(); cancelFilter(); closeDetail();
            model = null; filtered = Collections.emptyList(); filter = new Filter();
            pendingExport = null; pendingShare = null; pendingDuplicate = null;
            feedback = "已清空解析数据。系统剪贴板和已导出的文件由系统单独管理。";
            notification = feedback; error = false; changed();
        }

        void dispose() {
            closed = true;
            cancelSensitiveClipboardClear();
            Job job = active;
            active = null;
            if (job != null && job.cancellable) job.cancel();
            cancelFilter(); closeDetail();
            pendingExport = null; pendingShare = null; pendingDuplicate = null;
            importedFiles.clear(); model = null; filtered = Collections.emptyList(); observer.clear();
            main.removeCallbacksAndMessages(null);
            // Complete already accepted local-history commits before the worker exits.
            worker.shutdown();
        }
    }
}
