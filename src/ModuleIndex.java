import java.io.File;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// 全局模块索引：建立模块名 → 构建文件路径的映射
public class ModuleIndex {
    // 模块名 → 构建文件绝对路径
    private Map<String, String> moduleIndex;
    // 模块名 → 所属仓库路径
    private Map<String, String> moduleRepoMap;

    public ModuleIndex() {
        moduleIndex = new HashMap<>();
        moduleRepoMap = new HashMap<>();
    }

    // 新增：从解析结果构建索引（推荐方式）
    public void buildIndexFromParsed(Map<String, List<String>> moduleMap, List<File> buildFiles, ManifestParser manifestParser) {
        // 使用解析出的模块名建立索引
        for (String moduleName : moduleMap.keySet()) {
            // 查找该模块所属的构建文件
            File matchedFile = null;
            for (File file : buildFiles) {
                // 检查文件路径是否可能包含该模块
                if (file.getAbsolutePath().toLowerCase().contains(moduleName.toLowerCase()) ||
                        file.getParentFile().getName().equalsIgnoreCase(moduleName)) {
                    matchedFile = file;
                    break;
                }
            }

            if (matchedFile != null) {
                String absolutePath = matchedFile.getAbsolutePath();
                moduleIndex.put(moduleName, absolutePath);

                String repoPath = manifestParser.getRepoPath(moduleName);
                moduleRepoMap.put(moduleName, repoPath);

                System.out.println("索引模块: " + moduleName + " → " + absolutePath);
            } else {
                // 如果找不到对应文件，使用默认路径
                moduleIndex.put(moduleName, "未知路径");
                moduleRepoMap.put(moduleName, manifestParser.getDefaultPath());
                System.out.println("索引模块: " + moduleName + " → 未知路径");
            }
        }
        System.out.println("模块索引构建完成，共 " + moduleIndex.size() + " 个模块");
    }

    // 原有方法（保留）
    public void buildIndex(List<File> buildFiles, ManifestParser manifestParser) {
        for (File file : buildFiles) {
            String absolutePath = file.getAbsolutePath();
            String parentDir = file.getParent();

            // 解析文件名获取模块名（简化处理：使用父目录名）
            String moduleName = parentDir.substring(parentDir.lastIndexOf(File.separator) + 1);

            moduleIndex.put(moduleName, absolutePath);

            // 关联到仓库路径
            String repoPath = manifestParser.getRepoPath(moduleName);
            moduleRepoMap.put(moduleName, repoPath);

            System.out.println("索引模块: " + moduleName + " → " + absolutePath);
        }
        System.out.println("模块索引构建完成，共 " + moduleIndex.size() + " 个模块");
    }

    // 根据模块名获取构建文件路径
    public String getModulePath(String moduleName) {
        return moduleIndex.get(moduleName);
    }

    // 根据模块名获取仓库路径
    public String getRepoPath(String moduleName) {
        return moduleRepoMap.get(moduleName);
    }

    // 获取所有模块
    public Map<String, String> getModuleIndex() {
        return new HashMap<>(moduleIndex);
    }

    // 检查模块是否存在
    public boolean hasModule(String moduleName) {
        return moduleIndex.containsKey(moduleName);
    }
}