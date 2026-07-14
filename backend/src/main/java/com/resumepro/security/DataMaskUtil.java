package com.resumepro.security;

/**
 * 数据脱敏工具类
 * <p>
 * 对敏感信息（手机号、邮箱、API Key、身份证号）进行脱敏处理，
 * 用于日志输出和接口响应展示。
 *
 * @author ResumePro Team
 * @version 2.0.0
 */
public final class DataMaskUtil {

    private DataMaskUtil() {
        // 工具类禁止实例化
    }

    /**
     * 手机号脱敏：138****8888
     * <p>
     * 保留前 3 位和后 4 位，中间用 4 个 * 替代。
     *
     * @param phone 手机号
     * @return 脱敏后的手机号
     */
    public static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return phone;
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 邮箱脱敏：z***@email.com
     * <p>
     * 保留首字符和 @ 后域名部分，中间用 3 个 * 替代。
     *
     * @param email 邮箱
     * @return 脱敏后的邮箱
     */
    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return email;
        }
        int atIndex = email.indexOf("@");
        if (atIndex <= 1) {
            return "*" + email.substring(atIndex);
        }
        return email.charAt(0) + "***" + email.substring(atIndex);
    }

    /**
     * API Key 脱敏：sk-****xxxx
     * <p>
     * 保留前缀（如 sk-）和后 4 位，中间用 4 个 * 替代。
     *
     * @param apiKey API Key
     * @return 脱敏后的 API Key
     */
    public static String maskApiKey(String apiKey) {
        if (apiKey == null || apiKey.length() < 6) {
            return apiKey;
        }
        // 保留前缀（如 sk-）
        int prefixEnd = apiKey.indexOf("-");
        String prefix = prefixEnd > 0 ? apiKey.substring(0, prefixEnd + 1) : "";
        return prefix + "****" + apiKey.substring(apiKey.length() - 4);
    }

    /**
     * 身份证号脱敏：1101**********1234
     * <p>
     * 保留前 4 位和后 4 位，中间用 10 个 * 替代。
     *
     * @param idCard 身份证号
     * @return 脱敏后的身份证号
     */
    public static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 8) {
            return idCard;
        }
        return idCard.substring(0, 4) + "**********" + idCard.substring(idCard.length() - 4);
    }
}
