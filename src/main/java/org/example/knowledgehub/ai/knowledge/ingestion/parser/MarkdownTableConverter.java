package org.example.knowledgehub.ai.knowledge.ingestion.parser;

import lombok.extern.slf4j.Slf4j;
import org.apache.poi.xwpf.usermodel.XWPFTable;
import org.apache.poi.xwpf.usermodel.XWPFTableCell;
import org.apache.poi.xwpf.usermodel.XWPFTableRow;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * DOCX 表格转 Markdown 格式转换器。
 *
 * <p>将 Apache POI 的 XWPFTable 对象转换为 Markdown 表格字符串，
 * 使表格内容可以与文本段落一起作为普通文本块参与向量化和检索，
 * 避免表格结构丢失语义信息。
 *
 * <p>转换规则：表头行后自动插入 Markdown 分隔行（|---|），
 * 单元格内容中的换行符替换为空格以适应单行格式。
 */
@Component
@Slf4j
public class MarkdownTableConverter {

    /**
     * 将 XWPFTable 转换为 Markdown 表格字符串。
     *
     * @param table Apache POI 表格对象
     * @return Markdown 格式表格；空表格或异常返回空字符串
     */
    public String toMarkdown(XWPFTable table) {
        if (table == null) {
            return "";
        }

        List<XWPFTableRow> rows = table.getRows();
        if (rows.isEmpty()) {
            return "";
        }

        StringBuilder sb = new StringBuilder();

        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            XWPFTableRow row = rows.get(rowIndex);
            List<XWPFTableCell> cells = row.getTableCells();

            sb.append("|");
            for (XWPFTableCell cell : cells) {
                String cellText = extractCellText(cell);
                sb.append(cellText).append("|");
            }
            sb.append("\n");

            if (rowIndex == 0) {
                sb.append("|");
                for (int i = 0; i < cells.size(); i++) {
                    sb.append("---|");
                }
                sb.append("\n");
            }
        }

        return sb.toString().trim();
    }

    /**
     * 提取单元格文本内容，并将换行符替换为空格。
     */
    private String extractCellText(XWPFTableCell cell) {
        if (cell == null) {
            return "";
        }
        return cell.getText().replaceAll("[\\r\\n]+", " ").trim();
    }
}
