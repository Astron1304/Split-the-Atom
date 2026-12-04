package net.multyfora.sta.heat;

public interface SteamSink {

    double getPressure();

    double getTemperature();

    int receiveSteam(int amount);
}
