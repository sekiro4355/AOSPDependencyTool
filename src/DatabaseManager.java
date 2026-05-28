import java.sql.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// SQLite 数据库管理：保存 + 查询依赖
public class DatabaseManager {
    private static final String DB_URL = "jdbc:sqlite:aosp_deps.db";

    static {
        // 加载 SQLite 驱动
        try {
            Class.forName("org.sqlite.JDBC");
            System.out.println("SQLite 驱动加载成功");
        } catch (ClassNotFoundException e) {
            System.err.println("SQLite 驱动加载失败: " + e.getMessage());
        }
    }

    // 初始化表（满足 3NF：两张表设计）
    public void initTable() {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {

            // 删除旧表（如果存在）
            stmt.execute("DROP TABLE IF EXISTS dependencies");
            
            // 创建 modules 表：存储模块信息
            String createModulesTable = "CREATE TABLE IF NOT EXISTS modules (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "module_name TEXT NOT NULL UNIQUE)";
            stmt.execute(createModulesTable);
            
            // 创建 dependency_mapping 表：存储依赖映射关系
            String createMappingTable = "CREATE TABLE IF NOT EXISTS dependency_mapping (" +
                    "source_module_id INTEGER, " +
                    "target_module_id INTEGER, " +
                    "PRIMARY KEY (source_module_id, target_module_id), " +
                    "FOREIGN KEY (source_module_id) REFERENCES modules(id), " +
                    "FOREIGN KEY (target_module_id) REFERENCES modules(id))";
            stmt.execute(createMappingTable);
            
            System.out.println("数据库表初始化成功");

        } catch (Exception e) {
            System.err.println("数据库初始化失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // 获取模块ID，如果不存在则插入
    private int getOrInsertModuleId(Connection conn, String moduleName) throws SQLException {
        // 先查询是否存在
        String selectSql = "SELECT id FROM modules WHERE module_name = ?";
        try (PreparedStatement pstmt = conn.prepareStatement(selectSql)) {
            pstmt.setString(1, moduleName);
            ResultSet rs = pstmt.executeQuery();
            if (rs.next()) {
                return rs.getInt("id");
            }
        }
        
        // 不存在则插入
        String insertSql = "INSERT INTO modules (module_name) VALUES (?)";
        try (PreparedStatement pstmt = conn.prepareStatement(insertSql, Statement.RETURN_GENERATED_KEYS)) {
            pstmt.setString(1, moduleName);
            pstmt.executeUpdate();
            ResultSet rs = pstmt.getGeneratedKeys();
            if (rs.next()) {
                return rs.getInt(1);
            }
        }
        return -1;
    }

    // 保存依赖（使用规范化的两张表）
    public void saveDependencies(Map<String, List<String>> moduleMap) {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement()) {

            // 清空旧数据
            stmt.execute("DELETE FROM dependency_mapping");
            stmt.execute("DELETE FROM modules");
            System.out.println("清空旧数据");

            // 插入所有模块和依赖关系
            int moduleCount = 0;
            int depCount = 0;
            
            // 首先插入所有模块并建立 ID 映射
            Map<String, Integer> moduleIdMap = new java.util.HashMap<>();
            for (String moduleName : moduleMap.keySet()) {
                int id = getOrInsertModuleId(conn, moduleName);
                moduleIdMap.put(moduleName, id);
                moduleCount++;
            }
            
            // 同时插入依赖的目标模块（可能不在 moduleMap 的 key 中）
            for (List<String> deps : moduleMap.values()) {
                for (String dep : deps) {
                    if (!moduleIdMap.containsKey(dep)) {
                        int id = getOrInsertModuleId(conn, dep);
                        moduleIdMap.put(dep, id);
                        moduleCount++;
                    }
                }
            }
            
            // 插入依赖映射
            String insertMappingSql = "INSERT INTO dependency_mapping (source_module_id, target_module_id) VALUES (?, ?)";
            try (PreparedStatement pstmt = conn.prepareStatement(insertMappingSql)) {
                for (Map.Entry<String, List<String>> entry : moduleMap.entrySet()) {
                    int sourceId = moduleIdMap.get(entry.getKey());
                    for (String dep : entry.getValue()) {
                        int targetId = moduleIdMap.get(dep);
                        pstmt.setInt(1, sourceId);
                        pstmt.setInt(2, targetId);
                        pstmt.addBatch();
                        depCount++;
                    }
                }
                if (depCount > 0) {
                    pstmt.executeBatch();
                }
            }
            
            System.out.println("成功保存 " + moduleCount + " 个模块，" + depCount + " 条依赖关系");

        } catch (Exception e) {
            System.err.println("保存依赖失败: " + e.getMessage());
            e.printStackTrace();
        }
    }

    // 查询模块的直接依赖
    public List<String> queryModule(String moduleName) {
        return queryModuleDependencies(moduleName);
    }

    // 查询模块的直接依赖
    public List<String> queryModuleDependencies(String moduleName) {
        List<String> deps = new ArrayList<>();

        String sql = "SELECT m2.module_name FROM modules m1 " +
                     "JOIN dependency_mapping dm ON m1.id = dm.source_module_id " +
                     "JOIN modules m2 ON dm.target_module_id = m2.id " +
                     "WHERE m1.module_name = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, moduleName);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                deps.add(rs.getString("module_name"));
            }
            System.out.println("查询到模块 " + moduleName + " 的直接依赖: " + deps);

        } catch (Exception e) {
            System.err.println("查询依赖失败: " + e.getMessage());
            e.printStackTrace();
        }
        return deps;
    }

    // 查询模块被哪些模块依赖（反向查询）
    public List<String> queryModuleDependents(String moduleName) {
        List<String> dependents = new ArrayList<>();

        String sql = "SELECT m1.module_name FROM modules m1 " +
                     "JOIN dependency_mapping dm ON m1.id = dm.source_module_id " +
                     "JOIN modules m2 ON dm.target_module_id = m2.id " +
                     "WHERE m2.module_name = ?";

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement pstmt = conn.prepareStatement(sql)) {

            pstmt.setString(1, moduleName);
            ResultSet rs = pstmt.executeQuery();

            while (rs.next()) {
                dependents.add(rs.getString("module_name"));
            }
            System.out.println("查询到模块 " + moduleName + " 的直接被依赖: " + dependents);

        } catch (Exception e) {
            System.err.println("查询被依赖失败: " + e.getMessage());
            e.printStackTrace();
        }
        return dependents;
    }

    // 查询所有模块
    public List<String> listAllModules() {
        List<String> modules = new ArrayList<>();

        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery("SELECT module_name FROM modules ORDER BY module_name")) {

            while (rs.next()) {
                modules.add(rs.getString("module_name"));
            }
            System.out.println("查询到 " + modules.size() + " 个模块");

        } catch (Exception e) {
            System.err.println("查询模块列表失败: " + e.getMessage());
        }
        return modules;
    }

    // 测试数据库连接
    public void testConnection() {
        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            System.out.println("数据库连接成功");
        } catch (Exception e) {
            System.err.println("数据库连接失败: " + e.getMessage());
        }
    }
}