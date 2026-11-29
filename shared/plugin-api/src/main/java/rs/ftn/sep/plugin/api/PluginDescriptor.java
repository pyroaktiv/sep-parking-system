package rs.ftn.sep.plugin.api;

import java.util.List;

public record PluginDescriptor(String code, String name, String logoUrl, List<Setting> settings) {

    public record Setting(String key, String label, boolean required) {
    }
}
