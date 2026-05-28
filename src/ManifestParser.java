import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.SAXException;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import java.io.File;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

// Repo Manifest 解析器：解析 .repo/manifest.xml，建立仓库路径映射
public class ManifestParser {
    // 仓库名称 → 本地路径
    private Map<String, String> repoPaths;
    // 模块名称 → 仓库路径（用于快速查找）
    private Map<String, String> moduleToRepo;
    // 默认仓库路径（通常是项目根目录）
    private String defaultPath;

    public ManifestParser() {
        repoPaths = new HashMap<>();
        moduleToRepo = new HashMap<>();
    }

    // 解析 manifest 文件
    public boolean parseManifest(String aospRootPath) {
        File manifestFile = new File(aospRootPath + File.separator + ".repo" + File.separator + "manifest.xml");

        if (!manifestFile.exists()) {
            System.err.println("警告：未找到 manifest.xml，将使用默认路径模式");
            defaultPath = aospRootPath;
            return false;
        }

        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(manifestFile);
            doc.getDocumentElement().normalize();

            // 获取默认路径
            Element manifest = doc.getDocumentElement();
            defaultPath = manifest.getAttribute("defaultRevision");

            // 解析所有 <project> 标签
            NodeList projects = doc.getElementsByTagName("project");
            for (int i = 0; i < projects.getLength(); i++) {
                Element project = (Element) projects.item(i);
                String name = project.getAttribute("name");  // 仓库名（如 platform/frameworks/base）
                String path = project.getAttribute("path");  // 本地相对路径

                if (!path.isEmpty()) {
                    String fullPath = aospRootPath + File.separator + path;
                    repoPaths.put(name, fullPath);
                    // 提取模块名（路径最后一级）作为索引
                    String moduleName = path.substring(path.lastIndexOf(File.separator) + 1);
                    moduleToRepo.put(moduleName, fullPath);
                    System.out.println("仓库: " + name + " → " + fullPath);
                }
            }

            System.out.println("Manifest 解析完成，共 " + repoPaths.size() + " 个仓库");
            return true;

        } catch (ParserConfigurationException | SAXException | IOException e) {
            System.err.println("Manifest 解析失败: " + e.getMessage());
            defaultPath = aospRootPath;
            return false;
        }
    }

    // 根据模块名获取仓库路径
    public String getRepoPath(String moduleName) {
        // 1. 先尝试精确匹配
        if (moduleToRepo.containsKey(moduleName)) {
            return moduleToRepo.get(moduleName);
        }

        // 2. 尝试模糊匹配（模块名可能包含路径）
        for (Map.Entry<String, String> entry : repoPaths.entrySet()) {
            if (entry.getKey().contains(moduleName) || entry.getValue().contains(moduleName)) {
                return entry.getValue();
            }
        }

        // 3. 返回默认路径
        return defaultPath;
    }

    // 获取所有仓库路径
    public Map<String, String> getAllRepoPaths() {
        return new HashMap<>(repoPaths);
    }

    // 获取默认路径
    public String getDefaultPath() {
        return defaultPath;
    }
}