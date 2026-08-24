package purpleshift.core;

public final class DeliveryMission implements Mission {
    private final int required;
    private int progress;

    public DeliveryMission(int required) { this.required = required; }
    @Override public void onDelivered(int count) { progress += count; }
    @Override public int progress() { return progress; }
    @Override public int required() { return required; }
    @Override public String objective() { return "Спустить заказы"; }
}
