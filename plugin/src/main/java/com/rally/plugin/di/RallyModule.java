package com.rally.plugin.di;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.google.inject.Singleton;
import com.google.inject.multibindings.Multibinder;
import com.google.inject.name.Names;
import com.rally.infrastructure.storage.JsonRaceRepository;
import com.rally.infrastructure.storage.RaceRepository;
import com.rally.plugin.command.RallyCommand;
import com.rally.plugin.listener.EditorInventoryListener;
import com.rally.plugin.listener.MarkerBlockListener;
import com.rally.plugin.listener.RaceCrossingListener;
import com.rally.plugin.runtime.Messages;
import com.rally.plugin.runtime.RaceManager;
import com.rally.plugin.runtime.Settings;
import com.rally.plugin.runtime.beacon.CheckpointBeaconService;
import com.rally.plugin.runtime.beacon.TestInstanceBeams;
import com.rally.plugin.runtime.display.RaceScoreboardService;
import com.rally.plugin.runtime.display.RaceTimingService;
import com.rally.plugin.runtime.place.CrossingIndex;
import com.rally.plugin.runtime.prompt.ChatPromptManager;
import com.rally.plugin.runtime.prompt.RenameRacePrompt;
import com.rally.plugin.runtime.run.RaceRunService;
import com.rally.plugin.runtime.stage.RaceStageService;
import com.rally.plugin.ui.RaceUiService;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.file.Path;

/**
 * All wiring relies on constructor injection; singleton scope for stateful
 * services, JIT bindings for stateless listeners and commands.
 */
public final class RallyModule extends AbstractModule {

    private final JavaPlugin plugin;

    public RallyModule(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    protected void configure() {
        bind(JavaPlugin.class).toInstance(plugin);

        Path dataFolder = plugin.getDataFolder().toPath();
        bind(Path.class).annotatedWith(Names.named("dataFolder")).toInstance(dataFolder);

        // Plugin classloader: dynamic action classes are resolved through it.
        bind(ClassLoader.class).toInstance(plugin.getClass().getClassLoader());

        bind(RaceRepository.class).to(JsonRaceRepository.class);

        bind(Settings.class).in(Singleton.class);
        bind(Messages.class).in(Singleton.class);
        bind(RaceManager.class).in(Singleton.class);
        bind(CrossingIndex.class).in(Singleton.class);
        bind(RaceRunService.class).in(Singleton.class);
        bind(RaceTimingService.class).in(Singleton.class);
        bind(RaceScoreboardService.class).in(Singleton.class);
        bind(RaceStageService.class).in(Singleton.class);
        bind(RaceUiService.class).in(Singleton.class);
        bind(ChatPromptManager.class).in(Singleton.class);
        bind(RenameRacePrompt.class);
        bind(TestInstanceBeams.class).in(Singleton.class);
        bind(CheckpointBeaconService.class).in(Singleton.class);
        bind(com.rally.plugin.runtime.pause.RacePauseService.class).in(Singleton.class);
        bind(com.rally.plugin.runtime.pause.RacePauseListener.class);

        bind(RaceCrossingListener.class);
        bind(MarkerBlockListener.class);
        bind(EditorInventoryListener.class);
        bind(RallyCommand.class);
        bind(com.rally.plugin.command.ContinueRaceSubCommand.class);
        bind(com.rally.plugin.bootstrap.RallyBootstrap.class);

        // Editor inventory renderers (omega-racing pattern): one class per
        // screen, registered by layout id; new screens = one line here.
        bind(com.rally.plugin.ui.UiComponents.class).in(Singleton.class);
        Multibinder<com.rally.plugin.ui.InventoryRenderer> renderers =
            Multibinder.newSetBinder(binder(), com.rally.plugin.ui.InventoryRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.SetupRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.CheckpointAdjustRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.CaptureAdjustRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.RacersRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.RacersAddedRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.StatsRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.BlocksRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.MiscRenderer.class);
        renderers.addBinding().to(com.rally.plugin.ui.render.BeaconColorRenderer.class);
    }

    @Provides
    @Singleton
    public Gson provideGson() {
        return new GsonBuilder().setPrettyPrinting().create();
    }
}
