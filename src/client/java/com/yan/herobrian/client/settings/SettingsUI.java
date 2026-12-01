package com.yan.herobrian.client.settings;

import com.yan.herobrian.settings.DetectionMode;
import com.yan.herobrian.settings.Labeled;
import com.yan.herobrian.settings.Settings;
import com.yan.herobrian.settings.SpawnCatalog;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

public final class SettingsUI {

    private static final int W = 150;
    private static final int H = 20;
    private static final int GAP = 4;
    private static final int ROW = 24;
    private static final int PER_PAGE = 8;
    private static final Runnable NOOP = () -> {};

    private SettingsUI() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, width, height) -> {
            if (!(screen instanceof OptionsScreen)) return;

            Button entry = Button.builder(
                            Component.literal("Herobrian..."),
                            b -> open(new MenuScreen(screen)))
                    .bounds(width / 2 - W / 2, height - 52, W, H)
                    .build();

            Screens.getWidgets(screen).add(entry);
        });
    }

    private static void open(Screen next) {
        Minecraft.getInstance().gui.setScreen(next);
    }

    private static Button link(int x, int y, int w, String text, Screen target) {
        return Button.builder(Component.literal(text), b -> open(target))
                .bounds(x, y, w, H)
                .build();
    }

    private static <E extends Enum<E>> E next(E current) {
        E[] all = current.getDeclaringClass().getEnumConstants();
        return all[(current.ordinal() + 1) % all.length];
    }

    private static Component valueLabel(String prefix, Labeled value) {
        return Component.literal(prefix + ": ").append(value.label());
    }

    private static <E extends Enum<E> & Labeled> Button cycle(int x, int y, int w, String prefix,
                                                              Supplier<E> get, Consumer<E> set,
                                                              Runnable after) {
        return Button.builder(valueLabel(prefix, get.get()), b -> {
                    E value = next(get.get());
                    set.accept(value);
                    b.setMessage(valueLabel(prefix, value));
                    after.run();
                })
                .bounds(x, y, w, H)
                .build();
    }

    private static Component checkLabel(String label, boolean on) {
        return Component.literal((on ? "[X] " : "[ ] ") + label);
    }

    private static Button toggle(int x, int y, int w, String label, boolean initial, Consumer<Boolean> set) {
        boolean[] state = {initial};
        return Button.builder(checkLabel(label, initial), b -> {
                    state[0] = !state[0];
                    set.accept(state[0]);
                    b.setMessage(checkLabel(label, state[0]));
                })
                .bounds(x, y, w, H)
                .build();
    }

    private static class Base extends Screen {

        protected final Screen parent;

        Base(String title, Screen parent) {
            super(Component.literal(title));
            this.parent = parent;
        }

        protected int left() {
            return width / 2 - W / 2;
        }

        protected void addDone() {
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                    .bounds(left(), height - 28, W, H)
                    .build());
        }

        @Override
        public void onClose() {
            open(parent);
        }
    }

    private static final class MenuScreen extends Base {

        MenuScreen(Screen parent) {
            super("Herobrian Settings", parent);
        }

        @Override
        protected void init() {
            int x = left();
            int y = height / 6 + 24;

            addRenderableWidget(cycle(x, y, W, "Difficulty",
                    Settings::difficulty, Settings::setDifficulty, NOOP));
            y += ROW;
            addRenderableWidget(link(x, y, W, "Herobrine Target", new TargetScreen(this)));
            y += ROW;
            addRenderableWidget(link(x, y, W, "Herobrine Detection", new DetectionScreen(this)));
            y += ROW;
            addRenderableWidget(link(x, y, W, "Spawns In", new SpawnScreen(this)));

            addDone();
        }
    }

    private static final class TargetScreen extends Base {

        TargetScreen(Screen parent) {
            super("Herobrine Target", parent);
        }

        @Override
        protected void init() {
            int x = left();
            int y = height / 6 + 24;

            addRenderableWidget(cycle(x, y, W, "Mobs",
                    Settings::targetMobs, Settings::setTargetMobs, NOOP));
            y += ROW;
            addRenderableWidget(cycle(x, y, W, "Player",
                    Settings::targetPlayer, Settings::setTargetPlayer, NOOP));

            addDone();
        }
    }

    private static final class DetectionScreen extends Base {

        DetectionScreen(Screen parent) {
            super("Herobrine Detection", parent);
        }

        @Override
        protected void init() {
            int bx = width / 2 - W - GAP / 2;
            int sx = bx + W + GAP;
            int y = height / 6 + 24;

            addRenderableWidget(cycle(bx, y, W, "Mode",
                    Settings::detectionMode, Settings::setDetectionMode, this::rebuildWidgets));

            if (Settings.detectionMode() == DetectionMode.DETECTION_RADIUS) {
                addRenderableWidget(new RadiusSlider(sx, y, W, H));
            }

            addDone();
        }
    }

    private static final class RadiusSlider extends AbstractSliderButton {

        RadiusSlider(int x, int y, int w, int h) {
            super(x, y, w, h, Component.empty(), toValue(Settings.detectionChunks()));
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.literal("Radius: " + chunks() + " chunks"));
        }

        @Override
        protected void applyValue() {
            Settings.setDetectionChunks(chunks());
        }

        private int chunks() {
            return Settings.CHUNKS_MIN
                    + (int) Math.round(value * (Settings.CHUNKS_MAX - Settings.CHUNKS_MIN));
        }

        private static double toValue(int chunks) {
            return (chunks - Settings.CHUNKS_MIN)
                    / (double) (Settings.CHUNKS_MAX - Settings.CHUNKS_MIN);
        }
    }

    private static final class SpawnScreen extends Base {

        SpawnScreen(Screen parent) {
            super("Spawns In", parent);
        }

        @Override
        protected void init() {
            int x = left();
            int y = height / 6 + 24;

            addRenderableWidget(link(x, y, W, "Biomes",
                    new ListScreen(this, "Biomes", SpawnCatalog.biomes(),
                            Settings::isBiomeEnabled, Settings::setBiomeEnabled, 0)));
            y += ROW;
            addRenderableWidget(link(x, y, W, "Structures",
                    new ListScreen(this, "Structures", SpawnCatalog.structures(),
                            Settings::isStructureEnabled, Settings::setStructureEnabled, 0)));

            addDone();
        }
    }

    private static final class ListScreen extends Base {

        private static final int LIST_Y = 32;

        private final String heading;
        private final List<String> ids;
        private final Predicate<String> enabled;
        private final BiConsumer<String, Boolean> set;
        private final int page;

        ListScreen(Screen parent, String heading, List<String> ids,
                   Predicate<String> enabled, BiConsumer<String, Boolean> set, int page) {
            super(heading, parent);
            this.heading = heading;
            this.ids = ids;
            this.enabled = enabled;
            this.set = set;
            this.page = page;
        }

        @Override
        protected void init() {
            int pages = Math.max(1, (ids.size() + PER_PAGE - 1) / PER_PAGE);
            int start = page * PER_PAGE;
            int x = left();

            for (int i = 0; i < PER_PAGE && start + i < ids.size(); i++) {
                String id = ids.get(start + i);
                addRenderableWidget(toggle(x, LIST_Y + i * ROW, W, SpawnCatalog.label(id),
                        enabled.test(id), on -> set.accept(id, on)));
            }

            int navY = height - 52;
            if (page > 0) {
                addRenderableWidget(link(x, navY, W / 2 - 2, "< Prev",
                        new ListScreen(parent, heading, ids, enabled, set, page - 1)));
            }
            if (page < pages - 1) {
                addRenderableWidget(link(x + W / 2 + 2, navY, W / 2 - 2, "Next >",
                        new ListScreen(parent, heading, ids, enabled, set, page + 1)));
            }

            addDone();
        }
    }
}