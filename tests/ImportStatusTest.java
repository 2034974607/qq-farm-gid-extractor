import app.offline.friendhar.ImportStatus;

/** Behavior checks for the actual retained import state, without Android or user captures. */
public final class ImportStatusTest {
    private static int assertions;
    private static void check(boolean value, String label) {
        assertions++;
        if (!value) throw new AssertionError(label);
    }
    public static void main(String[] args) {
        ImportStatus empty = new ImportStatus(0, false, true, true);
        check(!empty.useful(), "empty import is not a useful extraction");
        check(!empty.shouldPrompt(), "empty file never prompts to delete");
        check(!empty.canDelete() && !empty.beginDelete(), "empty file cannot be deleted through result flow");
        check(empty.history == ImportStatus.History.ABSENT, "empty result does not claim saved history");
        ImportStatus code = new ImportStatus(0, true, true, true);
        check(code.useful() && code.shouldPrompt(), "code-only import can prompt without GIDs");
        check(code.history == ImportStatus.History.ABSENT, "code-only has no history");
        check(code.retentionWarning().contains("未生成历史") && code.retentionWarning().contains("登录 code"),
                "code-only warns that code cannot be restored from history");
        code.promptPending = false;
        check(!code.shouldPrompt() && code.canDelete(), "keep dismisses automatic prompt but permits later cleanup");
        check(code.beginDelete(), "explicit later confirmation starts deletion");
        check(!code.canDelete() && !code.beginDelete(), "in-flight deletion cannot be started twice");
        check(!code.shouldPrompt(), "in-flight deletion never auto-prompts");
        code.cleanup = ImportStatus.Cleanup.DELETED;
        check(!code.canDelete() && !code.shouldPrompt(), "deleted source cannot be retried");
        check(code.useful(), "deletion does not clear useful results");
        ImportStatus gids = new ImportStatus(3, false, true, true);
        check(gids.history == ImportStatus.History.PENDING, "GID import starts as unsaved");
        check(!gids.shouldPrompt() && !gids.canDelete() && !gids.beginDelete(), "pending save gates all cleanup entrypoints");
        gids.historySaved("synthetic-record-1");
        check(gids.history == ImportStatus.History.SAVED && "synthetic-record-1".equals(gids.historyId), "successful commit tracks exact record");
        check(gids.shouldPrompt() && gids.canDelete(), "successful save allows explicit cleanup");
        check(gids.historySummary().contains("3") && gids.historySummary().contains("已保存"), "saved status reports full count");
        check(gids.retentionWarning().contains("不保存昵称、等级、登录 code 或原始报文"), "saved GIDs do not imply full restore");
        gids.historyRemoved();
        check(gids.history == ImportStatus.History.REMOVED && gids.historyId == null, "history clear invalidates restore status");
        check(gids.retentionWarning().contains("已不在历史") && !gids.historySummary().contains("已保存"), "deleted history not advertised as saved");
        ImportStatus failed = new ImportStatus(2, true, true, true);
        failed.historyFailed();
        check(failed.shouldPrompt(), "save failure ends pending state without hiding warning");
        check(failed.retentionWarning().contains("保存失败") && failed.retentionWarning().contains("先复制或导出"), "failed save explicitly warns before deletion");
        check(failed.canDelete(), "save failure still leaves decision to explicit user confirmation");
        ImportStatus unverified = new ImportStatus(2, true, true, true);
        unverified.history = ImportStatus.History.UNVERIFIED;
        check(!unverified.historySummary().contains("已保存") && unverified.historySummary().contains("暂不可核对"),
                "failed disk verification cannot keep advertising saved history");
        ImportStatus readOnly = new ImportStatus(0, true, true, false);
        check(readOnly.shouldPrompt(), "read-only source can explain that it was retained");
        check(!readOnly.canDelete() && !readOnly.beginDelete(), "read-only source never enters delete operation");
        ImportStatus text = new ImportStatus(1, true, false, true);
        text.historySaved("synthetic-record-2");
        check(!text.shouldPrompt() && !text.canDelete() && !text.beginDelete(), "pasted text never acquires a file deletion target");
        for (ImportStatus.Cleanup blocked : new ImportStatus.Cleanup[]{ImportStatus.Cleanup.CHANGED,
                ImportStatus.Cleanup.UNCONFIRMED, ImportStatus.Cleanup.UNSUPPORTED, ImportStatus.Cleanup.DELETING,
                ImportStatus.Cleanup.DELETED}) {
            ImportStatus candidate = new ImportStatus(0, true, true, true);
            candidate.cleanup = blocked;
            check(!candidate.canDelete() && !candidate.beginDelete(), "unsafe or terminal source state cannot auto-retry: " + blocked);
        }
        ImportStatus sameCounts = new ImportStatus(2, true, true, true);
        sameCounts.historySaved("another-synthetic-record");
        check(failed.history == ImportStatus.History.FAILED, "a later successful import does not overwrite earlier save status");
        try { new ImportStatus(-1, false, false, false); throw new AssertionError("negative count accepted"); }
        catch (IllegalArgumentException expected) { check(true, "negative count rejected"); }
        try { gids.historySaved(""); throw new AssertionError("missing record accepted"); }
        catch (IllegalArgumentException expected) { check(true, "saved status requires record identity"); }
        System.out.println("PASS: " + assertions + " import/save/cleanup state assertions; synthetic inputs only.");
    }
}
