import java.io.File;
import java.util.ArrayList;
import java.util.List;

// 遍历AOSP目录，查找 Android.bp 和 Android.mk
public class DependencyScanner {
    // 新增：Manifest解析器引用
    private ManifestParser manifestParser;

    public DependencyScanner() {
        this.manifestParser = null;
    }

    // 新增：设置Manifest解析器
    public void setManifestParser(ManifestParser parser) {
        this.manifestParser = parser;
    }

    public List<File> scanAospFiles(String rootPath) {
        List<File> fileList = new ArrayList<>();
        File root = new File(rootPath);

        if (!root.exists() || !root.isDirectory()) {
            System.err.println("错误：" + rootPath + " 不是有效目录");
            return fileList;
        }

        System.out.println("开始扫描目录：" + rootPath);
        traverse(root, fileList);
        System.out.println("扫描完成，找到 " + fileList.size() + " 个构建文件");

        // 打印前10个文件路径，用于调试
        if (fileList.size() > 0) {
            System.out.println("前10个构建文件：");
            for (int i = 0; i < Math.min(10, fileList.size()); i++) {
                System.out.println("  " + fileList.get(i).getAbsolutePath());
            }
        }

        return fileList;
    }

    // 新增：扫描指定仓库路径
    public List<File> scanRepoPath(String repoPath) {
        List<File> fileList = new ArrayList<>();
        File root = new File(repoPath);
        
        if (!root.exists() || !root.isDirectory()) {
            System.err.println("警告：仓库路径不存在: " + repoPath);
            return fileList;
        }
        
        traverse(root, fileList);
        return fileList;
    }

    private void traverse(File dir, List<File> result) {
        if (!dir.isDirectory()) return;

        try {
            File[] files = dir.listFiles();
            if (files == null) return;

            for (File f : files) {
                if (f.isDirectory()) {
                    // 跳过一些不需要扫描的目录，提高效率
                    String dirName = f.getName();
                    if (dirName.equals(".git") || dirName.equals("out") || dirName.equals("build")) {
                        continue;
                    }
                    traverse(f, result);
                } else {
                    String name = f.getName();
                    if ("Android.bp".equals(name) || "Android.mk".equals(name)) {
                        result.add(f);
                    }
                }
            }
        } catch (SecurityException e) {
            System.err.println("无法访问目录：" + dir.getAbsolutePath() + " - " + e.getMessage());
        }
    }
}