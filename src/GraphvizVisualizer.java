import java.io.File;
import java.io.IOException;
import java.util.List;
import java.util.Map;

// Graphviz 可视化生成器：自动生成依赖关系图片
public class GraphvizVisualizer {

    // 支持的输出格式
    public enum OutputFormat {
        PNG, SVG, PDF, DOT
    }

    // 生成可视化图片
    public static boolean generateVisualization(Map<String, List<String>> moduleMap,
                                                String outputPath,
                                                OutputFormat format) {
        // 首先检查 Graphviz 是否安装
        if (!isGraphvizInstalled()) {
            System.err.println("未检测到 Graphviz，请先安装");
            System.err.println("   下载地址: https://graphviz.org/download/");
            return false;
        }

        // 生成 DOT 文件路径
        String dotPath = outputPath + ".dot";

        // 先导出 DOT 文件
        OutputExporter.exportToDot(moduleMap, dotPath);

        // 构建输出文件路径
        String extension = format.toString().toLowerCase();
        String finalOutputPath = outputPath + "." + extension;

        try {
            // 构建 dot 命令
            ProcessBuilder pb = new ProcessBuilder();
            pb.command("dot", "-T" + extension, dotPath, "-o", finalOutputPath);

            // 设置工作目录
            pb.directory(new File("."));

            // 执行命令
            Process process = pb.start();

            // 等待命令执行完成
            int exitCode = process.waitFor();

            if (exitCode == 0) {
                System.out.println("可视化图片生成成功: " + finalOutputPath);

                // 删除临时 DOT 文件
                File dotFile = new File(dotPath);
                if (dotFile.exists()) {
                    dotFile.delete();
                }

                return true;
            } else {
                System.err.println("Graphviz 命令执行失败，退出码: " + exitCode);
                return false;
            }

        } catch (IOException | InterruptedException e) {
            System.err.println("生成可视化图片失败: " + e.getMessage());
            return false;
        }
    }

    // 检查 Graphviz 是否安装
    public static boolean isGraphvizInstalled() {
        try {
            ProcessBuilder pb = new ProcessBuilder("dot", "-V");
            Process process = pb.start();
            int exitCode = process.waitFor();
            return exitCode == 0;
        } catch (IOException | InterruptedException e) {
            return false;
        }
    }

    // 生成带样式的可视化图片（增强版）
    public static boolean generateStyledVisualization(Map<String, List<String>> moduleMap,
                                                      String outputPath,
                                                      OutputFormat format,
                                                      boolean showCycleHighlight) {
        // 首先检查 Graphviz 是否安装
        if (!isGraphvizInstalled()) {
            System.err.println("未检测到 Graphviz，请先安装");
            return false;
        }

        // 构建带样式的 DOT 内容
        String dotContent = generateStyledDotContent(moduleMap, showCycleHighlight);
        String dotPath = outputPath + ".dot";

        // 写入 DOT 文件
        try {
            java.io.FileWriter writer = new java.io.FileWriter(dotPath);
            writer.write(dotContent);
            writer.close();
        } catch (IOException e) {
            System.err.println("写入 DOT 文件失败: " + e.getMessage());
            return false;
        }

        // 构建输出文件路径
        String extension = format.toString().toLowerCase();
        String finalOutputPath = outputPath + "." + extension;

        try {
            ProcessBuilder pb = new ProcessBuilder("dot", "-T" + extension, dotPath, "-o", finalOutputPath);
            pb.directory(new File("."));
            Process process = pb.start();

            int exitCode = process.waitFor();

            if (exitCode == 0) {
                System.out.println("带样式的可视化图片生成成功: " + finalOutputPath);

                // 删除临时 DOT 文件
                File dotFile = new File(dotPath);
                if (dotFile.exists()) {
                    dotFile.delete();
                }

                return true;
            } else {
                System.err.println("Graphviz 命令执行失败，退出码: " + exitCode);
                return false;
            }

        } catch (IOException | InterruptedException e) {
            System.err.println("生成可视化图片失败: " + e.getMessage());
            return false;
        }
    }

    // 生成带样式的 DOT 内容
    private static String generateStyledDotContent(Map<String, List<String>> moduleMap, boolean showCycle) {
        StringBuilder dot = new StringBuilder();

        dot.append("digraph AOSPDependencies {\n");
        dot.append("  rankdir=LR;\n");
        dot.append("  ranksep=0.8;\n");
        dot.append("  nodesep=0.5;\n");
        dot.append("\n");

        // 全局节点样式
        dot.append("  node [\n");
        dot.append("    shape=box,\n");
        dot.append("    style=\"filled,rounded\",\n");
        dot.append("    color=\"#4CAF50\",\n");
        dot.append("    fontcolor=white,\n");
        dot.append("    fontname=\"Microsoft YaHei\",\n");
        dot.append("    fontsize=11,\n");
        dot.append("    width=0.5,\n");
        dot.append("    height=0.3\n");
        dot.append("  ];\n");
        dot.append("\n");

        // 全局边样式
        dot.append("  edge [\n");
        dot.append("    color=\"#9E9E9E\",\n");
        dot.append("    arrowhead=open,\n");
        dot.append("    arrowsize=0.8\n");
        dot.append("  ];\n");
        dot.append("\n");

        // 添加节点和边
        for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
            String from = entry.getKey();
            for (String to : entry.getValue()) {
                dot.append("  \"").append(escapeDot(from)).append("\" -> \"").append(escapeDot(to)).append("\";\n");
            }
        }

        dot.append("}\n");

        return dot.toString();
    }

    // DOT 格式转义
    private static String escapeDot(String text) {
        if (text == null) return "";
        return text.replace("\"", "\\\"")
                .replace("\\", "\\\\");
    }
}