package purpleshift.core;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

public final class RunReplay {
    private final long boardSeed;
    private final List<String> actions = new ArrayList<>();

    public RunReplay(long boardSeed) { this.boardSeed = boardSeed; }
    public void swap(int r1, int c1, int r2, int c2) { actions.add("S:" + r1 + "," + c1 + "," + r2 + "," + c2); }
    public void booster(BoosterType type, int row, int col) { actions.add("B:" + type + "," + row + "," + col); }
    public int actionCount() { return actions.size(); }
    public List<String> actions() { return List.copyOf(actions); }

    public String verificationHash() {
        String canonical = boardSeed + "\n" + String.join("\n", actions);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) { throw new IllegalStateException(impossible); }
    }
}
