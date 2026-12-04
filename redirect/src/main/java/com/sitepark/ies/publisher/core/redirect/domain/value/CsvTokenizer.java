package com.sitepark.ies.publisher.core.redirect.domain.value;

import com.sitepark.ies.publisher.core.redirect.domain.exception.InvalidRedirectRuleException;
import java.util.ArrayList;
import java.util.List;

/** Splits the content of a CSV file into lines of fields, see RFC 4180. */
@SuppressWarnings({
  "PMD.CognitiveComplexity",
  "PMD.CyclomaticComplexity",
  "PMD.AvoidReassigningLoopVariables",
  "PMD.AvoidLiteralsInIfCondition",
  "PMD.AvoidDeeplyNestedIfStmts"
}) // a character state machine reads best in one method
final class CsvTokenizer {

  private CsvTokenizer() {}

  static void split(String content, List<List<String>> lines, List<Integer> lineNumbers) {
    char delimiter = detectDelimiter(content);
    List<String> fields = new ArrayList<>();
    StringBuilder field = new StringBuilder();
    boolean inQuotes = false;
    boolean quoted = false;
    int line = 1;
    int recordLine = 1;
    for (int i = 0; i < content.length(); i++) {
      char c = content.charAt(i);
      if (inQuotes) {
        if (c == '"' && i + 1 < content.length() && content.charAt(i + 1) == '"') {
          field.append('"');
          i++;
        } else if (c == '"') {
          inQuotes = false;
        } else {
          field.append(c);
          if (c == '\n') {
            line++;
          }
        }
      } else if (c == '"' && field.isEmpty()) {
        inQuotes = true;
        quoted = true;
      } else if (c == delimiter) {
        fields.add(field.toString());
        field.setLength(0);
      } else if (c == '\n' || c == '\r') {
        if (c == '\r' && i + 1 < content.length() && content.charAt(i + 1) == '\n') {
          i++;
        }
        endRecord(fields, field, quoted, recordLine, lines, lineNumbers);
        quoted = false;
        line++;
        recordLine = line;
      } else {
        field.append(c);
      }
    }
    if (inQuotes) {
      throw new InvalidRedirectRuleException("Unterminated quote in line " + recordLine);
    }
    endRecord(fields, field, quoted, recordLine, lines, lineNumbers);
  }

  private static void endRecord(
      List<String> fields,
      StringBuilder field,
      boolean quoted,
      int recordLine,
      List<List<String>> lines,
      List<Integer> lineNumbers) {
    boolean empty = fields.isEmpty() && field.isEmpty() && !quoted;
    if (!empty) {
      fields.add(field.toString());
      lines.add(new ArrayList<>(fields));
      lineNumbers.add(recordLine);
    }
    fields.clear();
    field.setLength(0);
  }

  private static char detectDelimiter(String content) {
    int end = content.indexOf('\n');
    String first = end < 0 ? content : content.substring(0, end);
    return first.contains(";") || !first.contains(",") ? ';' : ',';
  }
}
