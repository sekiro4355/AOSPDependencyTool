import java.io.File;
import java.nio.file.Files;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DependencyParser {

    // ==================== 通用模块匹配 ====================
    private static final Pattern MODULE_BLOCK_PATTERN = Pattern.compile(
            "\\w+\\s*\\{\\s*([\\s\\S]*?)\\s*\\}",
            Pattern.MULTILINE
    );
    private static final Pattern NAME_PATTERN = Pattern.compile(
            "name:\\s*[\"']([^\"']+)[\"']"
    );
    private static final Pattern DEPS_ARRAY_PATTERN = Pattern.compile(
            "(shared_libs|static_libs|deps)\\s*:\\s*\\[([\\s\\S]*?)\\]"
    );
    private static final Pattern DEP_ITEM_PATTERN = Pattern.compile(
            "[\"']([^\"']+)[\"']"
    );

    // ==================== Android.mk 专用匹配 ====================
    private static final Pattern MK_LOCAL_MODULE = Pattern.compile(
            "LOCAL_MODULE\\s*:=\\s*(\\w+)"
    );
    private static final Pattern MK_LOCAL_SHARED_LIBRARIES = Pattern.compile(
            "LOCAL_SHARED_LIBRARIES\\s*:=\\s*(.+)"
    );
    private static final Pattern MK_LOCAL_STATIC_LIBRARIES = Pattern.compile(
            "LOCAL_STATIC_LIBRARIES\\s*:=\\s*(.+)"
    );
    private static final Pattern MK_SPACE_SPLIT = Pattern.compile("\\s+");

    public Map<String, List<String>> parseAllFiles(List<File> files) {
        Map<String, List<String>> moduleMap = new HashMap<>();
        System.out.println("开始解析 " + files.size() + " 个文件（Android.bp + Android.mk）");

        for (File file : files) {
            try {
                String fileName = file.getName();
                String content = Files.readString(file.toPath()).replaceAll("\r\n", "\n");

                if (fileName.equals("Android.bp")) {
                    parseBpFile(content, moduleMap);
                } else if (fileName.equals("Android.mk")) {
                    parseMkFile(content, moduleMap);
                }
            } catch (Exception e) {
                System.err.println("解析失败: " + file.getName());
            }
        }
        System.out.println("解析完成，共 " + moduleMap.size() + " 个模块");
        return moduleMap;
    }

    // 解析 Android.bp
    private void parseBpFile(String content, Map<String, List<String>> moduleMap) {
        Matcher matcher = MODULE_BLOCK_PATTERN.matcher(content);
        while (matcher.find()) {
            String body = matcher.group(1);
            Matcher nameMatcher = NAME_PATTERN.matcher(body);
            if (nameMatcher.find()) {
                String module = nameMatcher.group(1).trim();
                List<String> deps = parseDepsInModule(body);
                moduleMap.put(module, deps);
                System.out.println("BP模块: " + module + " → " + deps);
            }
        }
    }

    // 解析 Android.mk
    private void parseMkFile(String content, Map<String, List<String>> moduleMap) {
        String[] lines = content.split("\n");
        String currentModule = null;
        Set<String> depsSet = new LinkedHashSet<>();

        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) continue;

            // 匹配模块名
            Matcher moduleMatcher = MK_LOCAL_MODULE.matcher(line);
            if (moduleMatcher.find()) {
                if (currentModule != null && !depsSet.isEmpty()) {
                    moduleMap.put(currentModule, new ArrayList<>(depsSet));
                }
                currentModule = moduleMatcher.group(1).trim();
                depsSet.clear();
            }

            // 匹配依赖
            Matcher sharedMatcher = MK_LOCAL_SHARED_LIBRARIES.matcher(line);
            Matcher staticMatcher = MK_LOCAL_STATIC_LIBRARIES.matcher(line);

            if (sharedMatcher.find()) addDeps(sharedMatcher.group(1), depsSet);
            if (staticMatcher.find()) addDeps(staticMatcher.group(1), depsSet);
        }

        // 最后一个模块
        if (currentModule != null && !depsSet.isEmpty()) {
            moduleMap.put(currentModule, new ArrayList<>(depsSet));
            System.out.println("MK模块: " + currentModule + " → " + depsSet);
        }
    }

    private void addDeps(String libLine, Set<String> depsSet) {
        String[] libs = MK_SPACE_SPLIT.split(libLine.trim());
        for (String lib : libs) {
            if (!lib.isEmpty()) depsSet.add(lib);
        }
    }

    private List<String> parseDepsInModule(String body) {
        Set<String> set = new LinkedHashSet<>();
        Matcher am = DEPS_ARRAY_PATTERN.matcher(body);
        while (am.find()) {
            Matcher im = DEP_ITEM_PATTERN.matcher(am.group(2));
            while (im.find()) {
                String d = im.group(1).trim();
                if (!d.isEmpty()) set.add(d);
            }
        }
        return new ArrayList<>(set);
    }
}