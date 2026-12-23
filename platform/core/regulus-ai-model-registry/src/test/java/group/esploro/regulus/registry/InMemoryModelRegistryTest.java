package group.esploro.regulus.registry;

import group.esploro.regulus.registry.ModelRegistryEntry.ModelType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class InMemoryModelRegistryTest {

    private final InMemoryModelRegistry registry = new InMemoryModelRegistry();

    @Test
    void getLatestVersionOrdersVersionsNumericallyNotAsStrings() {
        register("m", "1.9.0");
        register("m", "1.10.0");

        assertThat(registry.getLatestVersion("m").orElseThrow().version()).isEqualTo("1.10.0");
    }

    @Test
    void getVersionsByNameReturnsNewestFirst() {
        register("m", "1.2");
        register("m", "1.9.0");
        register("m", "2.0.0");
        register("m", "1.10.0");

        List<String> versions = registry.getVersionsByName("m").stream()
                .map(ModelRegistryEntry::version)
                .toList();

        assertThat(versions).containsExactly("2.0.0", "1.10.0", "1.9.0", "1.2");
    }

    @Test
    void nonNumericVersionsDoNotThrow() {
        register("m", "1.0.0-rc1");
        register("m", "1.0.0");
        register("m", "1.0.1");
        register("m", "1.10.0");
        register("m", "1.9a");

        assertThatCode(() -> {
            registry.getVersionsByName("m");
            registry.getLatestVersion("m");
        }).doesNotThrowAnyException();
        assertThat(registry.getVersionsByName("m")).hasSize(5);
    }


    @Test
    void getAuditHistoryReturnsUnmodifiableCopy() {
        ModelRegistryEntry entry = registry.register(ModelRegistryEntry.builder()
                .name("m")
                .version("1.0")
                .type(ModelType.LLM)
                .build());
        String id = entry.modelId();

        List<ModelAuditEntry> history = registry.getAuditHistory(id);
        assertThatThrownBy(history::clear)
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(registry.getAuditHistory(id))
                .hasSize(1)
                .extracting(ModelAuditEntry::action)
                .containsExactly(ModelAuditEntry.Action.REGISTER);
    }

    @Test
    void getAuditHistoryReturnsSnapshotUnchangedByLaterUpdates() {
        ModelRegistryEntry entry = registry.register(ModelRegistryEntry.builder()
                .name("m")
                .version("1.0")
                .type(ModelType.LLM)
                .build());
        String id = entry.modelId();

        List<ModelAuditEntry> before = registry.getAuditHistory(id);
        assertThat(before).hasSize(1);

        registry.updateStatus(id, ModelRegistryEntry.ModelStatus.VALIDATING, "tester");

        assertThat(before).hasSize(1);
        assertThat(registry.getAuditHistory(id))
                .hasSize(2)
                .extracting(ModelAuditEntry::action)
                .containsExactly(ModelAuditEntry.Action.REGISTER, ModelAuditEntry.Action.STATUS_CHANGE);
    }

    @Test
    void getAuditHistoryForUnknownModelIsEmptyAndUnmodifiable() {
        List<ModelAuditEntry> history = registry.getAuditHistory("unknown");
        assertThat(history).isEmpty();
        assertThatThrownBy(() -> history.add(null))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    private void register(String name, String version) {
        registry.register(ModelRegistryEntry.builder()
                .name(name)
                .version(version)
                .type(ModelType.LLM)
                .build());
    }
}
