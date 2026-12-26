package com.rally.plugin;

import com.google.inject.Guice;
import com.google.inject.Injector;
import com.rally.plugin.bootstrap.RallyBootstrap;
import com.rally.plugin.di.RallyModule;
import org.bukkit.plugin.java.JavaPlugin;

public final class RallyPlugin extends JavaPlugin {

    private Injector injector;
    private RallyBootstrap bootstrap;

    @Override
    public void onLoad() {
        injector = Guice.createInjector(new RallyModule(this));
        bootstrap = injector.getInstance(RallyBootstrap.class);
    }

    @Override
    public void onEnable() {
        bootstrap.onEnable();
    }

    @Override
    public void onDisable() {
        if (bootstrap != null) {
            bootstrap.onDisable();
        }
    }
}
