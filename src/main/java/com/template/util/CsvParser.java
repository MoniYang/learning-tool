package com.template.util;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 簡易 CSV 讀取工具（不需要額外套件）
 *
 * 支援：
 *   - 第一列是欄位名稱（header），之後每列用欄位名稱取值
 *   - 用雙引號包起來的欄位，裡面可以有逗號、換行；兩個雙引號 "" 代表一個雙引號
 *   - UTF-8，有沒有 BOM 都可以（Excel 存的 CSV 開頭常會有 BOM）
 */
public final class CsvParser {

    private CsvParser() {}

    /** 讀取整個 CSV，回傳每一列（欄位名稱 → 值）；空白列會略過 */
    public static List<Map<String, String>> read(Path file) throws IOException {
        String text = Files.readString(file, StandardCharsets.UTF_8);
        if (text.startsWith("﻿")) text = text.substring(1);   // 去掉 BOM

        List<List<String>> rows = parse(text);
        List<Map<String, String>> result = new ArrayList<>();
        if (rows.isEmpty()) return result;

        List<String> header = rows.get(0).stream().map(h -> h.trim().toLowerCase()).toList();
        for (int r = 1; r < rows.size(); r++) {
            List<String> cells = rows.get(r);
            if (cells.size() == 1 && cells.get(0).isBlank()) continue;   // 空白列
            Map<String, String> row = new HashMap<>();
            for (int c = 0; c < header.size(); c++) {
                row.put(header.get(c), c < cells.size() ? cells.get(c) : "");
            }
            result.add(row);
        }
        return result;
    }

    /** 把整段文字切成「列 → 欄位」 */
    static List<List<String>> parse(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < text.length(); i++) {
            char ch = text.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {   // "" → "
                        cell.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cell.append(ch);
                }
            } else if (ch == '"') {
                inQuotes = true;
            } else if (ch == ',') {
                row.add(cell.toString());
                cell.setLength(0);
            } else if (ch == '\n' || ch == '\r') {
                if (ch == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') i++;   // \r\n
                row.add(cell.toString());
                cell.setLength(0);
                rows.add(row);
                row = new ArrayList<>();
            } else {
                cell.append(ch);
            }
        }
        // 最後一列（檔案結尾沒有換行時）
        if (cell.length() > 0 || !row.isEmpty()) {
            row.add(cell.toString());
            rows.add(row);
        }
        return rows;
    }
}
