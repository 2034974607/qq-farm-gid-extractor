package app.offline.friendhar;

/** In-memory import state shared by the UI and its retained owner. No source content is persisted. */
public final class ImportStatus {
    public enum History { PENDING, SAVED, FAILED, ABSENT, REMOVED, UNVERIFIED }
    public enum Cleanup { AVAILABLE, UNSUPPORTED, DELETING, DELETED, CHANGED, UNCONFIRMED }
    public final int gidCount;
    public final boolean codeAvailable;
    public final boolean fileBacked;
    public History history;
    public Cleanup cleanup;
    public String historyId;
    public boolean promptPending;

    public ImportStatus(int gidCount, boolean codeAvailable, boolean fileBacked, boolean deleteSupported) {
        if (gidCount < 0) throw new IllegalArgumentException("Negative GID count");
        this.gidCount = gidCount;
        this.codeAvailable = codeAvailable;
        this.fileBacked = fileBacked;
        history = gidCount == 0 ? History.ABSENT : History.PENDING;
        cleanup = fileBacked && deleteSupported ? Cleanup.AVAILABLE : Cleanup.UNSUPPORTED;
        promptPending = fileBacked && useful();
    }

    public boolean useful() { return gidCount > 0 || codeAvailable; }
    public boolean shouldPrompt() {
        return promptPending && fileBacked && useful() && history != History.PENDING
                && (cleanup == Cleanup.AVAILABLE || cleanup == Cleanup.UNSUPPORTED);
    }
    public boolean canDelete() {
        return fileBacked && useful() && history != History.PENDING && cleanup == Cleanup.AVAILABLE;
    }
    public boolean beginDelete() {
        if (!canDelete()) return false;
        promptPending = false;
        cleanup = Cleanup.DELETING;
        return true;
    }
    public void historySaved(String recordId) {
        if (recordId == null || recordId.isEmpty()) throw new IllegalArgumentException("Record ID required");
        historyId = recordId;
        history = History.SAVED;
    }
    public void historyFailed() { historyId = null; history = History.FAILED; }
    public void historyRemoved() { historyId = null; history = gidCount == 0 ? History.ABSENT : History.REMOVED; }
    public String resultSummary() {
        return "提取到 " + gidCount + " 个去重 GID；登录 code " + (codeAvailable ? "可用" : "不可用") + "。";
    }
    public String historySummary() {
        switch (history) {
            case PENDING: return "正在保存本次 GID 历史，请稍候。";
            case SAVED: return "本次 " + gidCount + " 个去重 GID 已保存到历史。";
            case FAILED: return "本次 GID 历史保存失败，请先复制或导出结果。";
            case UNVERIFIED: return "本次 GID 历史暂不可核对，请先复制或导出结果。";
            case REMOVED: return "本次 GID 已不在历史中，请先复制或导出结果。";
            default: return "本次没有 GID，未生成历史记录。";
        }
    }
    public String retentionWarning() {
        return historySummary() + "\n\n历史只保存去重 GID，不保存昵称、等级、登录 code 或原始报文。"
                + "code 和原始报文仅在当前解析结果中可用；替换或清空结果、进程结束后无法从历史恢复。"
                + "删除源文件前，请确认需要的内容已复制或导出。";
    }
}
