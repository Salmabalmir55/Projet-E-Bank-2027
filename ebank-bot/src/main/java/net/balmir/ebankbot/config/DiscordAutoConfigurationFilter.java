package net.balmir.ebankbot.config;

import java.util.Arrays;

import org.springframework.boot.autoconfigure.AutoConfigurationImportFilter;
import org.springframework.boot.autoconfigure.AutoConfigurationMetadata;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;

public class DiscordAutoConfigurationFilter implements AutoConfigurationImportFilter, EnvironmentAware {
    private Environment environment;

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Override
    public boolean[] match(String[] autoConfigurationClasses, AutoConfigurationMetadata autoConfigurationMetadata) {
        boolean[] matches = new boolean[autoConfigurationClasses.length];
        Arrays.fill(matches, true);

        if (!environment.getProperty("discord.enabled", Boolean.class, false)) {
            for (int i = 0; i < autoConfigurationClasses.length; i++) {
                if (autoConfigurationClasses[i] != null
                        && autoConfigurationClasses[i].startsWith("com.zgamelogic.discord.")) {
                    matches[i] = false;
                }
            }
        }

        return matches;
    }
}
