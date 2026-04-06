package org.example.knowledgehub.utils;

import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.mindrot.jbcrypt.BCrypt;

import java.util.regex.Pattern;

public class PasswordUtils {

    /**
     * 密码加密函数（private 私有方法）
     * @param rawPassword 原始明文密码
     * @return 加密后的哈希密码（可直接存数据库）
     */
    public static String encryptPassword(String rawPassword) {
        // BCrypt 会自动生成盐值并加密，无需手动处理盐
        return BCrypt.hashpw(rawPassword, BCrypt.gensalt());
    }

    /**
     * 密码校验函数（公开方法，用于登录验证）
     * @param rawPassword 用户输入的明文密码
     * @param encodedPassword 数据库中存储的加密密码
     * @return 匹配返回true，不匹配返回false
     */
    public static boolean checkPassword(String rawPassword, String encodedPassword) {
        return BCrypt.checkpw(rawPassword, encodedPassword);
    }

    /**
     * 校验密码合理性
     * @param password  用户密码
     * @param checkedPassword   确认密码
     */
    public static void checkPasswordRegistering(String password, String checkedPassword){
        if(!password.equals(checkedPassword)){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "两次输入的密码不一致");
        }
        if(password.length() < 6 || checkedPassword.length() < 6){
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "密码过短");
        }
        //校验密码强度
        int count = 0;
        // 包含数字
        if (Pattern.compile("[0-9]").matcher(password).find()) count++;
        // 包含小写字母
        if (Pattern.compile("[a-z]").matcher(password).find()) count++;
        // 包含大写字母
        if (Pattern.compile("[A-Z]").matcher(password).find()) count++;
        // 包含特殊符号（非数字、字母的都算）
        if (Pattern.compile("[^a-zA-Z0-9]").matcher(password).find()) count++;

        if (count < 3) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "密码强度不足，必须包含 数字、大写字母、小写字母、特殊符号 中的至少3种");
        }
    }


}