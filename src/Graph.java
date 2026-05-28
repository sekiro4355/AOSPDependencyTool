// 有向图 DAG + 环检测 + 拓扑排序
import java.util.*;

public class Graph {
    private final Map<String, List<String>> adjList;
    private boolean hasCycle;
    private List<String> cyclePath;

    public Graph() {
        adjList = new HashMap<>();
        cyclePath = new ArrayList<>();
    }

    // 添加边
    public void addEdge(String from, String to) {
        if (from == null || to == null) return;
        adjList.computeIfAbsent(from, k -> new ArrayList<>()).add(to);
        adjList.computeIfAbsent(to, k -> new ArrayList<>());
    }

    // 批量添加模块依赖
    public void addModuleDependencies(String module, List<String> deps) {
        if (module == null || deps == null) return;
        for (String dep : deps) {
            addEdge(module, dep);
        }
    }

    // 获取邻接表，用于全局依赖图的绘制
    public Map<String, List<String>> getAdjList() {
        return new HashMap<>(adjList);
    }

    // 获取反向邻接表（被依赖关系）
    public Map<String, List<String>> getReverseAdjList() {
        Map<String, List<String>> reverse = new HashMap<>();
        for (String from : adjList.keySet()) {
            for (String to : adjList.getOrDefault(from, Collections.emptyList())) {
                reverse.computeIfAbsent(to, k -> new ArrayList<>()).add(from);
            }
        }
        return reverse;
    }

    // 获取某个模块的依赖项（直接依赖）
    public List<String> getDirectDependencies(String module) {
        return adjList.getOrDefault(module, Collections.emptyList());
    }

    // 获取某个模块的被依赖项（哪些模块依赖它）
    public List<String> getDependents(String module) {
        Map<String, List<String>> reverse = getReverseAdjList();
        return reverse.getOrDefault(module, Collections.emptyList());
    }

    // 获取某个模块的所有依赖（递归获取所有层级）
    public List<String> getAllDependencies(String module) {
        Set<String> visited = new HashSet<>();
        List<String> result = new ArrayList<>();
        collectDependencies(module, visited, result);
        return result;
    }

    private void collectDependencies(String module, Set<String> visited, List<String> result) {
        if (visited.contains(module)) return;
        visited.add(module);

        for (String dep : adjList.getOrDefault(module, Collections.emptyList())) {
            if (!visited.contains(dep)) {
                result.add(dep);
                collectDependencies(dep, visited, result);
            }
        }
    }

    // 获取某个模块的所有被依赖项（递归获取所有层级）
    public List<String> getAllDependents(String module) {
        Map<String, List<String>> reverse = getReverseAdjList();
        Set<String> visited = new HashSet<>();
        List<String> result = new ArrayList<>();
        collectDependents(module, reverse, visited, result);
        return result;
    }

    private void collectDependents(String module, Map<String, List<String>> reverse,
                                   Set<String> visited, List<String> result) {
        if (visited.contains(module)) return;
        visited.add(module);

        for (String dependent : reverse.getOrDefault(module, Collections.emptyList())) {
            if (!visited.contains(dependent)) {
                result.add(dependent);
                collectDependents(dependent, reverse, visited, result);
            }
        }
    }

    // ====================== 环检测 ======================
    public boolean hasCycle() {
        Set<String> visited = new HashSet<>();
        Set<String> recStack = new HashSet<>();
        cyclePath.clear();
        hasCycle = false;

        for (String node : adjList.keySet()) {
            if (!visited.contains(node)) {
                dfs(node, visited, recStack, new ArrayList<>());
                if (hasCycle) return true;
            }
        }
        return false;
    }

    private void dfs(String node, Set<String> visited, Set<String> recStack, List<String> path) {
        if (hasCycle) return;
        if (recStack.contains(node)) {
            hasCycle = true;
            int idx = path.indexOf(node);
            cyclePath = new ArrayList<>(path.subList(idx, path.size()));
            cyclePath.add(node);
            return;
        }
        if (visited.contains(node)) return;

        visited.add(node);
        recStack.add(node);
        path.add(node);

        for (String neighbor : adjList.getOrDefault(node, Collections.emptyList())) {
            dfs(neighbor, visited, recStack, path);
        }

        recStack.remove(node);
        path.remove(path.size() - 1);
    }

    public List<String> getCyclePath() {
        return new ArrayList<>(cyclePath);
    }

    // ====================== 拓扑排序 ======================
    public List<String> topologicalSort() {
        if (hasCycle()) {
            System.out.println("图存在环，无法进行拓扑排序");
            return Collections.emptyList();
        }

        Set<String> visited = new HashSet<>();
        Stack<String> stack = new Stack<>();

        for (String node : adjList.keySet()) {
            if (!visited.contains(node)) {
                dfsTopo(node, visited, stack);
            }
        }

        List<String> result = new ArrayList<>();
        while (!stack.isEmpty()) {
            result.add(stack.pop());
        }
        return result;
    }

    private void dfsTopo(String node, Set<String> visited, Stack<String> stack) {
        visited.add(node);
        for (String neighbor : adjList.getOrDefault(node, Collections.emptyList())) {
            if (!visited.contains(neighbor)) {
                dfsTopo(neighbor, visited, stack);
            }
        }
        stack.push(node);
    }

    // ====================== 工具方法 ======================
    public Set<String> getNodes() {
        return new HashSet<>(adjList.keySet());
    }

    public List<String> getDependencies(String node) {
        return adjList.getOrDefault(node, Collections.emptyList());
    }
}