package org.example.knowledgehub.service.impl;

import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.ext.gfm.tables.TableCell;
import org.commonmark.node.Block;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.Code;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.HardLineBreak;
import org.commonmark.node.Heading;
import org.commonmark.node.Image;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.ListBlock;
import org.commonmark.node.Node;
import org.commonmark.node.SoftLineBreak;
import org.commonmark.node.Text;
import org.commonmark.node.ThematicBreak;
import org.commonmark.parser.Parser;
import org.example.knowledgehub.exception.BusinessException;
import org.example.knowledgehub.exception.ErrorCode;
import org.example.knowledgehub.exception.ThrowUtils;
import org.example.knowledgehub.model.entity.CommunityPostFormat;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

record CommunityPostContent(String title, String content, String summary, Set<Long> imageIds) {

    static final String IMAGE_URL_PREFIX = "/api/media/community/";
    private static final int MAX_ARTICLE_LENGTH = 20_000;
    private static final int MAX_SUMMARY_LENGTH = 200;
    private static final int MAX_IMAGE_REFERENCES = 20;
    private static final Pattern IMAGE_URL = Pattern.compile(IMAGE_URL_PREFIX + "([1-9][0-9]{0,18})");
    private static final Pattern LINE_BREAK = Pattern.compile("\\R");
    private static final Pattern WHITESPACE = Pattern.compile("[\\p{IsWhite_Space}\\u001c-\\u001f]+");
    private static final Parser MARKDOWN = Parser.builder()
            .enabledBlockTypes(Set.of(BlockQuote.class, Heading.class, FencedCodeBlock.class,
                    ListBlock.class, IndentedCodeBlock.class, ThematicBreak.class))
            .extensions(List.of(TablesExtension.create()))
            .build();

    static CommunityPostContent from(CommunityPostFormat format, String title, String content) {
        if (format == CommunityPostFormat.PLAIN) {
            ThrowUtils.throwIf(title != null, ErrorCode.PARAMS_ERROR, "短动态不能设置标题");
            String normalized = normalizePlain(content, 1_000);
            return new CommunityPostContent(null, normalized, summarize(normalized), Set.of());
        }

        String articleTitle = normalizePlain(title, 100);
        ThrowUtils.throwIf(LINE_BREAK.matcher(articleTitle).find(), ErrorCode.PARAMS_ERROR, "文章标题必须为单行");
        ThrowUtils.throwIf(content == null || content.codePointCount(0, content.length()) > MAX_ARTICLE_LENGTH
                        || content.codePoints().allMatch(CommunityPostContent::isWhitespace),
                ErrorCode.PARAMS_ERROR, "文章正文不能为空或超过 20000 个字符");

        var nodes = new ArrayDeque<Node>();
        nodes.push(MARKDOWN.parse(content));
        var text = new StringBuilder();
        var imageIds = new LinkedHashSet<Long>();
        int imageCount = 0;
        while (!nodes.isEmpty()) {
            Node node = nodes.pop();
            if (node instanceof Image image) {
                ThrowUtils.throwIf(++imageCount > MAX_IMAGE_REFERENCES,
                        ErrorCode.PARAMS_ERROR, "文章最多允许 20 处图片引用");
                imageIds.add(parseImageId(image.getDestination()));
                continue;
            }
            if (node instanceof FencedCodeBlock || node instanceof IndentedCodeBlock) {
                continue;
            }
            if (node instanceof Text literal) {
                text.append(literal.getLiteral());
            } else if (node instanceof Code code) {
                text.append(code.getLiteral());
            } else if (node instanceof Block || node instanceof SoftLineBreak || node instanceof HardLineBreak
                    || node instanceof TableCell) {
                text.append(' ');
            }
            for (Node child = node.getLastChild(); child != null; child = child.getPrevious()) {
                nodes.push(child);
            }
        }
        String excerpt = WHITESPACE.matcher(text).replaceAll(" ").strip();
        return new CommunityPostContent(articleTitle, content, summarize(excerpt.isEmpty() ? articleTitle : excerpt),
                Set.copyOf(imageIds));
    }

    static String normalizePlain(String text, int limit) {
        String message = "文本去除首尾空白后须为 1 到 " + limit + " 个字符";
        ThrowUtils.throwIf(text == null, ErrorCode.PARAMS_ERROR, message);
        int start = 0;
        int end = text.length();
        while (start < end && isWhitespace(text.charAt(start))) {
            start++;
        }
        while (end > start && isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        int length = text.codePointCount(start, end);
        ThrowUtils.throwIf(length == 0 || length > limit, ErrorCode.PARAMS_ERROR, message);
        return text.substring(start, end);
    }

    private static boolean isWhitespace(int character) {
        return Character.isWhitespace(character) || Character.isSpaceChar(character) || character == 0x85;
    }

    private static String summarize(String text) {
        int length = text.codePointCount(0, text.length());
        return text.substring(0, text.offsetByCodePoints(0, Math.min(length, MAX_SUMMARY_LENGTH)));
    }

    private static long parseImageId(String destination) {
        var matcher = IMAGE_URL.matcher(destination);
        String message = "图片须经站内上传后插入";
        ThrowUtils.throwIf(!matcher.matches(), ErrorCode.PARAMS_ERROR, message);
        try {
            return Long.parseLong(matcher.group(1));
        } catch (NumberFormatException e) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, message);
        }
    }
}
