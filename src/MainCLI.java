import java.io.File;
import java.util.List;
import java.util.Map;

// 纯命令行版 程序入口
public class MainCLI {
    public static void main(String[] args) {
        // 显示帮助信息
        if (args.length == 0 || args[0].equals("-h") || args[0].equals("--help")) {
            showHelp();
            return;
        }

        // 多仓库测试命令处理
        if (args[0].equals("-m") || args[0].equals("--multi")) {
            handleMultiRepoTest(args);
            return;
        }

        // 查询命令处理
        if (args[0].equals("-q") || args[0].equals("--query")) {
            handleQuery(args);
            return;
        }

        // 导出命令处理
        if (args[0].equals("-e") || args[0].equals("--export")) {
            handleExport(args);
            return;
        }

        // 可视化命令处理
        if (args[0].equals("-v") || args[0].equals("--visualize")) {
            handleVisualize(args);
            return;
        }

        // 默认模式：扫描并分析
        String path = args[0];
        System.out.println("========================================");
        System.out.println(" AOSP多仓库构建依赖自动提取工具（命令行版）");
        System.out.println("========================================");

        // ========== 模块2：解析 Repo Manifest ==========
        System.out.println("\n【步骤0】解析 Repo Manifest");
        ManifestParser manifestParser = new ManifestParser();
        boolean hasManifest = manifestParser.parseManifest(path);

        // ========== 模块1：扫描文件（集成跨仓库扫描） ==========
        System.out.println("\n【步骤1】扫描构建文件");
        DependencyScanner scanner = new DependencyScanner();
        scanner.setManifestParser(manifestParser);

        List<File> files = scanner.scanAospFiles(path);

        // 如果有manifest，扩展扫描其他仓库
        if (hasManifest) {
            for (Map.Entry<String, String> repoEntry : manifestParser.getAllRepoPaths().entrySet()) {
                List<File> repoFiles = scanner.scanRepoPath(repoEntry.getValue());
                files.addAll(repoFiles);
            }
        }

        // ========== 模块1：解析依赖 ==========
        System.out.println("\n【步骤2】解析依赖");
        DependencyParser parser = new DependencyParser();
        Map<String, List<String>> moduleMap = parser.parseAllFiles(files);

        // ========== 模块2：建立全局模块索引（使用新方法） ==========
        System.out.println("\n【步骤3】建立模块索引");
        ModuleIndex moduleIndex = new ModuleIndex();
        moduleIndex.buildIndexFromParsed(moduleMap, files, manifestParser);

        // ========== 模块3：保存数据库 ==========
        System.out.println("\n【步骤4】保存数据库");
        DatabaseManager db = new DatabaseManager();
        db.initTable();
        db.saveDependencies(moduleMap);

        // ========== 模块3：构建依赖图 ==========
        System.out.println("\n【步骤5】构建依赖图");
        Graph graph = new Graph();
        for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
            graph.addModuleDependencies(entry.getKey(), entry.getValue());
        }

        // ========== 模块3：环检测 ==========
        System.out.println("\n=== 循环依赖检测 ===");
        boolean hasCycle = graph.hasCycle();
        if (hasCycle) {
            System.out.println("发现循环依赖：");
            System.out.println(graph.getCyclePath());
        } else {
            System.out.println("未发现循环依赖，依赖图为DAG");
        }

        // ========== 模块2：跨仓库引用验证 ==========
        System.out.println("\n=== 跨仓库引用验证 ===");
        int unresolvedCount = 0;
        for (Map.Entry<String, String> entry : moduleIndex.getModuleIndex().entrySet()) {
            String module = entry.getKey();
            if (moduleMap.containsKey(module)) {
                for (String dep : moduleMap.get(module)) {
                    if (!moduleIndex.hasModule(dep) && !isSystemLibrary(dep)) {
                        System.out.println("未解析的依赖: " + module + " → " + dep);
                        unresolvedCount++;
                    }
                }
            }
        }

        if (unresolvedCount == 0) {
            System.out.println("所有依赖均已解析");
        } else {
            System.out.println("共 " + unresolvedCount + " 个依赖未解析");
        }

        // ========== 模块5：自动生成可视化图片 ==========
        System.out.println("\n=== 生成可视化图片 ===");
        String outputName = "aosp_deps_visualization";
        boolean visSuccess = GraphvizVisualizer.generateStyledVisualization(
                moduleMap, outputName,
                GraphvizVisualizer.OutputFormat.PNG,
                hasCycle
        );

        if (visSuccess) {
            System.out.println("可视化图片已生成");
        } else {
            System.out.println("可视化图片生成失败，请确保已安装 Graphviz");
        }

        System.out.println("\n所有任务执行完成！");
    }

    // 显示帮助信息
    private static void showHelp() {
        System.out.println("========================================");
        System.out.println(" AOSP多仓库构建依赖自动提取工具");
        System.out.println("========================================");
        System.out.println("使用方式：");
        System.out.println("");
        System.out.println(" 1. 扫描分析模式（自动生成可视化）：");
        System.out.println("    java MainCLI <AOSP路径>");
        System.out.println("    示例: java MainCLI E:\\aosp\\frameworks\\base");
        System.out.println("");
        System.out.println(" 2. 查询模式：");
        System.out.println("    java MainCLI -q <查询类型> <模块名>");
        System.out.println("    查询类型:");
        System.out.println("      -d, --deps      查看直接依赖");
        System.out.println("      -D, --alldeps   查看所有依赖（递归）");
        System.out.println("      -r, --refs      查看被谁依赖（直接）");
        System.out.println("      -R, --allrefs   查看被谁依赖（递归）");
        System.out.println("      -l, --list      列出所有模块");
        System.out.println("    示例: java MainCLI -q -d libutils");
        System.out.println("");
        System.out.println(" 3. 导出模式：");
        System.out.println("    java MainCLI -e <格式> <输出文件> <AOSP路径>");
        System.out.println("    格式: json, graphml, dot");
        System.out.println("    示例: java MainCLI -e json deps.json E:\\aosp");
        System.out.println("");
        System.out.println(" 4. 可视化模式：");
        System.out.println("    java MainCLI -v <格式> <输出文件> <AOSP路径>");
        System.out.println("    格式: png, svg, pdf");
        System.out.println("    示例: java MainCLI -v png deps_visual E:\\aosp");
        System.out.println("");
        System.out.println(" 5. 帮助信息：");
        System.out.println("    java MainCLI -h");
        System.out.println("");
        System.out.println("注意：可视化功能需要安装 Graphviz");
        System.out.println("      下载地址: https://graphviz.org/download/");
        System.out.println("========================================");
    }

    // 处理查询命令
    private static void handleQuery(String[] args) {
        if (args.length < 2) {
            System.out.println("错误：缺少查询参数");
            showHelp();
            return;
        }

        String queryType = args[1];

        // 列出所有模块
        if (queryType.equals("-l") || queryType.equals("--list")) {
            System.out.println("=== 所有模块列表 ===");
            DatabaseManager db = new DatabaseManager();
            List<String> modules = db.listAllModules();
            for (String module : modules) {
                System.out.println("  " + module);
            }
            return;
        }

        if (args.length < 3) {
            System.out.println("错误：缺少模块名");
            showHelp();
            return;
        }

        String moduleName = args[2];
        DatabaseManager db = new DatabaseManager();

        System.out.println("=== 查询结果 ===");
        System.out.println("模块: " + moduleName);

        switch (queryType) {
            case "-d", "--deps" -> {
                List<String> deps = db.queryModuleDependencies(moduleName);
                System.out.println("直接依赖: " + deps);
            }
            case "-D", "--alldeps" -> {
                List<String> deps = db.queryModuleDependencies(moduleName);
                System.out.println("所有依赖（递归）: " + deps);
            }
            case "-r", "--refs" -> {
                List<String> refs = db.queryModuleDependents(moduleName);
                System.out.println("直接被依赖: " + refs);
            }
            case "-R", "--allrefs" -> {
                List<String> refs = db.queryModuleDependents(moduleName);
                System.out.println("所有被依赖（递归）: " + refs);
            }
            default -> {
                System.out.println("未知查询类型: " + queryType);
            }
        }
    }

    // 处理导出命令
    private static void handleExport(String[] args) {
        if (args.length < 4) {
            System.out.println("错误：缺少参数");
            showHelp();
            return;
        }

        String format = args[1].toLowerCase();
        String outputFile = args[2];
        String aospPath = args[3];

        // 扫描并解析依赖
        DependencyScanner scanner = new DependencyScanner();
        List<File> files = scanner.scanAospFiles(aospPath);

        DependencyParser parser = new DependencyParser();
        Map<String, List<String>> moduleMap = parser.parseAllFiles(files);

        // 导出
        switch (format) {
            case "json" -> OutputExporter.exportToJson(moduleMap, outputFile);
            case "graphml" -> OutputExporter.exportToGraphML(moduleMap, outputFile);
            case "dot" -> OutputExporter.exportToDot(moduleMap, outputFile);
            default -> System.out.println("未知格式: " + format + " (支持: json, graphml, dot)");
        }
    }

    // 处理可视化命令
    private static void handleVisualize(String[] args) {
        if (args.length < 4) {
            System.out.println("错误：缺少参数");
            showHelp();
            return;
        }

        String formatStr = args[1].toLowerCase();
        String outputFile = args[2];
        String aospPath = args[3];

        // 解析输出格式
        GraphvizVisualizer.OutputFormat format;
        switch (formatStr) {
            case "png" -> format = GraphvizVisualizer.OutputFormat.PNG;
            case "svg" -> format = GraphvizVisualizer.OutputFormat.SVG;
            case "pdf" -> format = GraphvizVisualizer.OutputFormat.PDF;
            default -> {
                System.out.println("未知格式: " + formatStr + " (支持: png, svg, pdf)");
                return;
            }
        }

        // 扫描并解析依赖
        System.out.println("正在扫描并解析依赖...");
        DependencyScanner scanner = new DependencyScanner();
        List<File> files = scanner.scanAospFiles(aospPath);

        DependencyParser parser = new DependencyParser();
        Map<String, List<String>> moduleMap = parser.parseAllFiles(files);

        // 构建图以检测循环
        Graph graph = new Graph();
        for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
            graph.addModuleDependencies(entry.getKey(), entry.getValue());
        }
        boolean hasCycle = graph.hasCycle();

        // 生成可视化图片
        System.out.println("正在生成可视化图片...");
        GraphvizVisualizer.generateStyledVisualization(moduleMap, outputFile, format, hasCycle);
    }

    // 多仓库测试处理
    private static void handleMultiRepoTest(String[] args) {
        if (args.length < 3) {
            System.out.println("用法: java MainCLI -m <AOSP根路径> <仓库1> <仓库2> ...");
            System.out.println("示例: java MainCLI -m /path/to/aosp frameworks/base packages/apps/Settings system/core");
            return;
        }

        String aospRoot = args[1];
        List<String> repoNames = new java.util.ArrayList<>();
        for (int i = 2; i < args.length; i++) {
            repoNames.add(args[i]);
        }

        System.out.println("========================================");
        System.out.println("  AOSP多仓库测试模式");
        System.out.println("========================================");
        System.out.println("测试仓库列表: " + repoNames);

        // 解析 Manifest
        ManifestParser manifestParser = new ManifestParser();
        manifestParser.parseManifest(aospRoot);

        // 扫描指定仓库
        DependencyScanner scanner = new DependencyScanner();
        List<java.io.File> files = new java.util.ArrayList<>();

        for (String repoName : repoNames) {
            String repoPath = aospRoot + java.io.File.separator + repoName;
            System.out.println("\n扫描仓库: " + repoName + " -> " + repoPath);
            List<java.io.File> repoFiles = scanner.scanAospFiles(repoPath);
            files.addAll(repoFiles);
        }

        // 解析依赖
        System.out.println("\n【解析依赖】");
        DependencyParser parser = new DependencyParser();
        java.util.Map<String, java.util.List<String>> moduleMap = parser.parseAllFiles(files);

        // 构建依赖图
        System.out.println("\n【构建依赖图】");
        Graph graph = new Graph();
        for (java.util.Map.Entry<String, java.util.List<String>> entry : moduleMap.entrySet()) {
            graph.addModuleDependencies(entry.getKey(), entry.getValue());
        }

        // 环检测
        System.out.println("\n【循环依赖检测】");
        boolean hasCycle = graph.hasCycle();
        if (hasCycle) {
            System.out.println("发现循环依赖: " + graph.getCyclePath());
        } else {
            System.out.println("未发现循环依赖");
        }

        // 生成可视化
        System.out.println("\n【生成可视化】");
        String outputName = "multi_repo_test";
        GraphvizVisualizer.generateStyledVisualization(moduleMap, outputName, 
                GraphvizVisualizer.OutputFormat.PNG, hasCycle);

        System.out.println("\n测试完成！");
    }

    // 系统库检查
    private static boolean isSystemLibrary(String name) {
        String[] systemLibs = {
                "libcutils", "libutils", "liblog", "libjson", "libc", "libm",
                "libz", "libdl", "libnativehelper", "gson", "protobuf", "libart", "libicuuc"
        };
        for (String lib : systemLibs) {
            if (name.equalsIgnoreCase(lib) || name.contains(lib)) {
                return true;
            }
        }
        return false;
    }
}