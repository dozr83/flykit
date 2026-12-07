package backtool.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

public class KnowledgeStore {

    private static final Logger logger =
            Logger.getLogger(KnowledgeStore.class.getName());
    private static final TypeReference<List<KnowledgeGroup>> LIST_TYPE =
            new TypeReference<>() {};
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    // data file: the configured knowledge dir when set, else the
    // standard app config dir; resolved per instance so a dir
    // change takes effect by re-creating this store
    private final Path file;

    private final List<KnowledgeGroup> groups = new ArrayList<>();

    public KnowledgeStore() {
        file = resolveFile();
        boolean exists = Files.exists(file);
        load();
        if (!exists && groups.isEmpty()) {
            groups.add(new KnowledgeGroup("常用"));
        }
    }

    /** The directory holding knowledge.json (also the UI "open dir" target). */
    public Path getDataDir() {
        return file.getParent();
    }

    public List<KnowledgeGroup> getGroups() {
        return groups;
    }

    public void addGroup(String name) {
        groups.add(new KnowledgeGroup(name));
        save();
    }

    private static Path resolveFile() {
        String configured = ConfigStore.getProperty("knowledge.dataDir");
        Path dir = configured == null || configured.isBlank()
                ? ConfigStore.CONFIG_DIR_PATH
                : Paths.get(configured.trim());
        return dir.resolve("knowledge.json");
    }

    public void save() {
        try {
            Files.createDirectories(file.getParent());
            try (Writer writer = Files.newBufferedWriter(
                    file, StandardCharsets.UTF_8)) {
                MAPPER.writerWithDefaultPrettyPrinter()
                        .writeValue(writer, groups);
            }
        } catch (IOException e) {
            logger.log(Level.WARNING, "保存知识卡片失败", e);
        }
    }

    private void load() {
        if (!Files.exists(file)) {
            return;
        }
        try (Reader reader = Files.newBufferedReader(
                file, StandardCharsets.UTF_8)) {
            List<KnowledgeGroup> loaded = MAPPER.readValue(reader, LIST_TYPE);
            if (loaded == null) {
                return;
            }
            for (KnowledgeGroup group : loaded) {
                if (group.name == null) {
                    group.name = "未命名";
                }
                if (group.items == null) {
                    group.items = new ArrayList<>();
                }
                group.items.removeIf(item -> item == null
                        || item.path == null || item.path.isBlank());
                groups.add(group);
            }
        } catch (IOException | RuntimeException e) {
            logger.log(Level.WARNING, "读取知识卡片失败", e);
        }
    }
}
