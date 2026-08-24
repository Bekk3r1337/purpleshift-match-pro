package purpleshift.core;

public class Achievement {

    private final String id;
    private final String title;
    private final String description;
    private boolean unlocked = false;

    public Achievement(String id, String title, String description) {
        this.id = id;
        this.title = title;
        this.description = description;
    }

    public void unlock() {
        unlocked = true;
    }

    public void setUnlocked(boolean unlocked) { this.unlocked = unlocked; }

    public boolean isUnlocked() {
        return unlocked;
    }

    public String getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }
}
