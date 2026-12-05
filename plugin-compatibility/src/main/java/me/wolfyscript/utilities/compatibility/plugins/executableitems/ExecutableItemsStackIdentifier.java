package me.wolfyscript.utilities.compatibility.plugins.executableitems;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonGetter;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import com.ssomar.score.api.executableitems.ExecutableItemsAPI;
import com.ssomar.score.api.executableitems.config.ExecutableItemObjectInterface;
import com.ssomar.score.api.executableitems.config.ExecutableItemsManagerInterface;
import com.wolfyscript.utilities.KeyedStaticId;
import com.wolfyscript.utilities.bukkit.dependency.PluginIntegrationDependencyResolver;
import com.wolfyscript.utilities.bukkit.dependency.PluginIntegrationDependencyResolverSettings;
import com.wolfyscript.utilities.bukkit.world.items.reference.ItemCreateContext;
import com.wolfyscript.utilities.bukkit.world.items.reference.LegacyParser;
import com.wolfyscript.utilities.bukkit.world.items.reference.StackIdentifier;
import com.wolfyscript.utilities.bukkit.world.items.reference.StackIdentifierParser;
import com.wolfyscript.utilities.dependency.DependencyResolverSettings;
import me.wolfyscript.utilities.api.WolfyUtilCore;
import me.wolfyscript.utilities.compatibility.plugins.ExecutableItemsIntegration;
import me.wolfyscript.utilities.util.NamespacedKey;
import me.wolfyscript.utilities.util.inventory.ItemUtils;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@KeyedStaticId(key = "executableitems")
@DependencyResolverSettings(PluginIntegrationDependencyResolver.class)
@PluginIntegrationDependencyResolverSettings(pluginName = ExecutableItemsIntegration.PLUGIN_NAME, integration = ExecutableItemsIntegration.class)
public class ExecutableItemsStackIdentifier implements StackIdentifier {

    public static final NamespacedKey ID = NamespacedKey.wolfyutilties("executableitems");

    /**
     * IDs of ExecutableItems that were already reported as missing, to avoid spamming the log
     * when the same item is requested repeatedly (e.g. while rendering a recipe).
     */
    private static final Set<String> LOGGED_MISSING_IDS = ConcurrentHashMap.newKeySet();

    @JsonIgnore
    private final ExecutableItemsManagerInterface manager;
    private final String id;
    private final Map<String, String> variables;
    private final Integer usage;

    @JsonCreator
    public ExecutableItemsStackIdentifier(@JsonProperty("id") String id, @JsonProperty("variables") Map<String, String> variables, @JsonProperty("usage") Integer usage) {
        this.manager = ExecutableItemsAPI.getExecutableItemsManager();
        this.id = id;
        this.variables = immutableCopy(variables);
        this.usage = usage;
    }

    public ExecutableItemsStackIdentifier(ExecutableItemsManagerInterface manager, String id) {
        this(manager, id, Map.of(), null);
    }

    public ExecutableItemsStackIdentifier(ExecutableItemsManagerInterface manager, String id, Map<String, String> variables, Integer usage) {
        this.id = id;
        this.manager = manager;
        this.variables = immutableCopy(variables);
        this.usage = usage;
    }

    private ExecutableItemsStackIdentifier(ExecutableItemsStackIdentifier other) {
        this.id = other.id;
        this.manager = other.manager;
        this.variables = other.variables;
        this.usage = other.usage;
    }

    @JsonGetter("id")
    public String getId() {
        return id;
    }

    @JsonGetter("variables")
    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public Map<String, String> getVariables() {
        return variables;
    }

    @JsonGetter("usage")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public Integer getUsage() {
        return usage;
    }

    @Override
    public ItemStack stack(ItemCreateContext context) {
        return manager.getExecutableItem(id).map(item -> {
            if (variables.isEmpty() && usage == null) {
                return item.buildItem(context.amount(), context.player());
            }
            return item.buildItem(context.amount(), Optional.ofNullable(usage), context.player(), variables);
        }).orElseGet(() -> {
            logMissingItem();
            return new ItemStack(Material.AIR);
        });
    }

    private void logMissingItem() {
        if (LOGGED_MISSING_IDS.add(id)) {
            WolfyUtilCore.getInstance().getLogger().warning("ExecutableItem '" + id + "' not found; using air instead");
        }
    }

    @Override
    public boolean matchesIgnoreCount(ItemStack other, boolean exact) {
        if (ItemUtils.isAirOrNull(other)) return false;
        if (!manager.getExecutableItem(other).map(exeItem -> exeItem.getId().equals(id)).orElse(false)) return false;
        if (variables.isEmpty()) return true;
        ExecutableItemObjectInterface itemObject = ExecutableItemsAPI.getExecutableItemObject(other);
        if (itemObject == null || !itemObject.isValid()) return false;
        Map<String, String> otherVariables = itemObject.getVariablesValues();
        if (otherVariables == null) return false;
        for (Map.Entry<String, String> variable : variables.entrySet()) {
            String otherValue = otherVariables.get(variable.getKey());
            if (otherValue == null || !matchesVariable(variable.getValue(), otherValue)) return false;
        }
        return true;
    }

    @Override
    public ExecutableItemsRef convert(double weight, int amount) {
        ExecutableItemsRef ref = new ExecutableItemsRef(manager, id);
        ref.setWeight(weight);
        ref.setAmount(amount);
        return ref;
    }

    @Override
    public NamespacedKey getNamespacedKey() {
        return ID;
    }

    private static Map<String, String> immutableCopy(Map<String, String> variables) {
        if (variables == null || variables.isEmpty()) return Map.of();
        return Collections.unmodifiableMap(new LinkedHashMap<>(variables));
    }

    private static boolean matchesVariable(String required, String actual) {
        Double requiredValue = parseNumber(required);
        Double actualValue = parseNumber(actual);
        if (requiredValue != null && actualValue != null) {
            return actualValue >= requiredValue;
        }
        return Objects.equals(required, actual);
    }

    private static Double parseNumber(String value) {
        if (value == null) return null;
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    public static class Parser implements StackIdentifierParser<ExecutableItemsStackIdentifier>, LegacyParser<ExecutableItemsStackIdentifier> {

        private final ExecutableItemsManagerInterface manager;

        public Parser(ExecutableItemsManagerInterface manager) {
            this.manager = manager;
        }

        @Override
        public int priority() {
            return 1800;
        }

        @Override
        public Optional<ExecutableItemsStackIdentifier> from(ItemStack itemStack) {
            if (ItemUtils.isAirOrNull(itemStack)) return Optional.empty();
            return manager.getExecutableItem(itemStack).map(exeItem -> {
                Map<String, String> variables = Map.of();
                Integer usage = null;
                ExecutableItemObjectInterface itemObject = ExecutableItemsAPI.getExecutableItemObject(itemStack);
                if (itemObject != null && itemObject.isValid()) {
                    Map<String, String> itemVariables = itemObject.getVariablesValues();
                    if (itemVariables != null) variables = itemVariables;
                    usage = itemObject.getUsage();
                }
                return new ExecutableItemsStackIdentifier(manager, exeItem.getId(), variables, usage);
            });
        }

        @Override
        public NamespacedKey getNamespacedKey() {
            return ID;
        }

        @Override
        public DisplayConfiguration displayConfig() {
            return new DisplayConfiguration.SimpleDisplayConfig(
                    Component.text("ExecutableItems").color(NamedTextColor.GOLD).decorate(TextDecoration.BOLD),
                    new DisplayConfiguration.MaterialIconSettings(Material.GOLDEN_SWORD)
            );
        }

        @Override
        public Optional<ExecutableItemsStackIdentifier> from(JsonNode legacyData) {
            return Optional.of(new ExecutableItemsStackIdentifier(manager, legacyData.asText()));
        }
    }

}
