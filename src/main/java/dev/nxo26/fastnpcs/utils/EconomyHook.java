package dev.nxo26.fastnpcs.utils;

import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.RegisteredServiceProvider;

import java.lang.reflect.Method;

public final class EconomyHook {

    private final Object economy;
    private final Method has;
    private final Method withdraw;

    public EconomyHook() {
        Object service = null;
        Method has = null;
        Method withdraw = null;
        try {
            Class<?> economyClass = Class.forName("net.milkbowl.vault.economy.Economy");
            RegisteredServiceProvider<?> provider = Bukkit.getServicesManager().getRegistration(economyClass);
            if (provider != null) {
                service = provider.getProvider();
                has = economyClass.getMethod("has", OfflinePlayer.class, double.class);
                withdraw = economyClass.getMethod("withdrawPlayer", OfflinePlayer.class, double.class);
            }
        } catch (Throwable ignored) {
        }
        this.economy = service;
        this.has = has;
        this.withdraw = withdraw;
    }

    public boolean isEnabled() {
        return economy != null;
    }

    public boolean has(Player player, double amount) {
        if (economy == null) {
            return true;
        }
        try {
            return (Boolean) has.invoke(economy, player, amount);
        } catch (Exception exception) {
            return true;
        }
    }

    public void withdraw(Player player, double amount) {
        if (economy == null || amount <= 0) {
            return;
        }
        try {
            withdraw.invoke(economy, player, amount);
        } catch (Exception ignored) {
        }
    }
}
