package app.offline.friendhar;

/** Display only aggregate parser outcomes, never payloads or credentials. */
public final class ResultText {
    private ResultText() { }

    public static String title(Core.Result result, int uniqueCount) {
        if (uniqueCount == 0) return "本次未提取到 GID";
        return "已提取 " + uniqueCount + " 个 GID"
                + (result.diagnosis() == Core.Result.Diagnosis.FRIENDS_FOUND_WITH_SKIPS ? " · 有跳过" : "");
    }

    public static String explanation(Core.Result result, boolean har) {
        String message;
        switch (result.diagnosis()) {
            case NO_WSS_CONNECTION:
                message = "HAR 中没有 WSS 连接。请捕获游戏的加密 WebSocket 连接，并导出包含消息内容的完整 HAR。"; break;
            case NO_WEBSOCKET_FRAMES:
                message = "找到 WSS 连接，但没有 WebSocket 消息。请在捕获期间打开游戏好友页面，再导出包含 WebSocket 消息的 HAR。"; break;
            case NO_VALID_BINARY_FRAMES:
                message = "扫描到消息，但没有可解码的二进制负载。请检查 HAR 是否包含 payload.type=3 和有效 Base64 buffer；文本帧暂不支持。"; break;
            case NO_VALID_PROTOBUF_FRAMES:
                message = "二进制负载已解码，但未通过 Protobuf 结构校验。请检查捕获工具是否导出完整原始负载，避免截断或额外封装。"; break;
            case NO_FRIENDPB_MESSAGES:
                message = "已读取有效 Protobuf，但未匹配 friendpb 好友服务。"
                        + (har ? "请在捕获期间打开好友页面，重新导出对应消息。" : "请使用包含好友响应的完整 HEX；通用报文仍可查看。"); break;
            case NO_SUPPORTED_FRIEND_RESPONSE:
                message = "找到 friendpb 消息，但未找到已支持的 SyncAll / GetGameFriends 响应。请求、推送和未知方法不会推断为好友列表。"; break;
            case MALFORMED_FRIEND_MESSAGES:
                message = "好友消息的头部或响应结构校验失败。完整原始报文仍可检查；请确认负载完整，协议变化可能需要更新识别规则。"; break;
            case MALFORMED_FRIEND_RECORDS:
                message = "找到已支持的响应，但候选好友记录未通过字段类型、GID 范围或完整性校验。请检查完整报文及解析提示。"; break;
            case EMPTY_FRIEND_RESPONSE:
                message = "已解析支持的好友响应，响应中没有可提取记录。可重新打开好友页面再捕获；这不能证明账号没有好友。"; break;
            case FRIENDS_FOUND_WITH_SKIPS:
                message = "已保留通过校验的好友记录；部分帧或好友结构被跳过。详细原因和完整计数可在解析提示及统计中查看。"; break;
            default:
                message = "好友记录已通过已验证的响应字段规则提取。";
        }
        return message;
    }

    public static String codeStatus(Core.Result result, boolean har) {
        if (!har) return "HEX 不含 WSS 登录请求地址。";
        if (!result.latestWssCode.isEmpty()) return "登录 code 已提取，可在上方卡片确认查看或复制。";
        return result.latestWssEntryIndex < 0 ? "没有可提取登录 code 的 WSS 连接。"
                : "最新 WSS 连接没有可用登录 code，不使用旧连接的凭证。";
    }
}
