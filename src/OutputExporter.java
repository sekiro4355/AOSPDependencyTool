import java.io.FileWriter;
import java.io.IOException;
import java.util.List;
import java.util.Map;

// 输出导出器：支持 JSON、GraphML、DOT 格式导出
public class OutputExporter {

    // ========== JSON 格式导出 ==========
    public static void exportToJson(Map<String, List<String>> moduleMap, String outputPath) {
        try (FileWriter writer = new FileWriter(outputPath)) {
            StringBuilder json = new StringBuilder();
            json.append("{\n");
            json.append("  \"modules\": [\n");

            int count = 0;
            for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
                if (count > 0) json.append(",\n");
                json.append("    {\n");
                json.append("      \"name\": \"").append(entry.getKey()).append("\",\n");
                json.append("      \"dependencies\": [");

                List<String> deps = entry.getValue();
                for (int i = 0; i < deps.size(); i++) {
                    if (i > 0) json.append(", ");
                    json.append("\"").append(deps.get(i)).append("\"");
                }
                json.append("]");
                json.append("\n    }");
                count++;
            }

            json.append("\n  ]\n");
            json.append("}\n");

            writer.write(json.toString());
            System.out.println("JSON 格式导出成功: " + outputPath);
        } catch (IOException e) {
            System.err.println("JSON 导出失败: " + e.getMessage());
        }
    }

    // ========== GraphML 格式导出 ==========
    public static void exportToGraphML(Map<String, List<String>> moduleMap, String outputPath) {
        try (FileWriter writer = new FileWriter(outputPath)) {
            StringBuilder graphml = new StringBuilder();
            graphml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
            graphml.append("<graphml xmlns=\"http://graphml.graphdrawing.org/xmlns\">\n");
            graphml.append("  <key id=\"d0\" for=\"node\" attr.name=\"name\" attr.type=\"string\"/>\n");
            graphml.append("  <graph id=\"G\" edgedefault=\"directed\">\n");

            // 添加节点
            for (String module : moduleMap.keySet()) {
                graphml.append("    <node id=\"").append(escapeXml(module)).append("\">\n");
                graphml.append("      <data key=\"d0\">").append(escapeXml(module)).append("</data>\n");
                graphml.append("    </node>\n");
            }

            // 添加边
            for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
                String from = entry.getKey();
                for (String to : entry.getValue()) {
                    graphml.append("    <edge source=\"").append(escapeXml(from)).append("\" target=\"").append(escapeXml(to)).append("\"/>\n");
                }
            }

            graphml.append("  </graph>\n");
            graphml.append("</graphml>\n");

            writer.write(graphml.toString());
            System.out.println("GraphML 格式导出成功: " + outputPath);
        } catch (IOException e) {
            System.err.println("GraphML 导出失败: " + e.getMessage());
        }
    }

    // ========== DOT 格式导出 ==========
    public static void exportToDot(Map<String, List<String>> moduleMap, String outputPath) {
        try (FileWriter writer = new FileWriter(outputPath)) {
            StringBuilder dot = new StringBuilder();
            dot.append("digraph AOSPDependencies {\n");
            dot.append("  rankdir=LR;\n");
            dot.append("  node [shape=box, style=filled, color=\"#4CAF50\", fontcolor=white];\n");
            dot.append("  edge [color=\"#9E9E9E\"];\n\n");

            for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
                String from = entry.getKey();
                for (String to : entry.getValue()) {
                    dot.append("  \"").append(escapeDot(from)).append("\" -> \"").append(escapeDot(to)).append("\";\n");
                }
            }

            dot.append("}\n");

            writer.write(dot.toString());
            System.out.println("DOT 格式导出成功: " + outputPath);
        } catch (IOException e) {
            System.err.println("DOT 导出失败: " + e.getMessage());
        }
    }

    // XML 转义
    private static String escapeXml(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;");
    }

    // DOT 格式转义
    private static String escapeDot(String text) {
        if (text == null) return "";
        return text.replace("\"", "\\\"")
                .replace("\\", "\\\\");
    }
}