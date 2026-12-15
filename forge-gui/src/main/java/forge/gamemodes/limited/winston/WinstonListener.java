package forge.gamemodes.limited.winston;

/** Receives the events of a draft. {@link WinstonRunner} calls it on its worker thread. */
public interface WinstonListener {
    void onEvent(WinstonEvent event);
}
