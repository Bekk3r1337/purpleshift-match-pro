package purpleshift.core;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ProgressionTest {
    @Test
    void aRestartGetsFreshMissionProgress() {
        LevelDefinition definition = new LevelDefinition(1, "Test", "Zone", "", "", 20,
                List.of(MissionSpec.remove(TileType.GOFRA, 3)), List.of(), 0, LevelModifier.NONE);
        Level first = definition.createSession();
        first.getMissions().get(0).onTilesRemoved(java.util.Map.of(TileType.GOFRA, 3));
        assertTrue(first.isCompleted());

        Level restarted = definition.createSession();
        assertFalse(restarted.isCompleted());
        assertEquals(0, restarted.getMissions().get(0).progress());
    }

    @Test
    void carryPerkIsAppliedToTheNewBoard() {
        GameProgress progress = new GameProgress();
        LevelDefinition definition = new LevelDefinition(1, "Test", "Zone", "", "", 15,
                List.of(MissionSpec.score(10)), List.of(), 0, LevelModifier.NONE);
        GameSession session = new GameSession(definition, progress, false, Perk.PLUS_MOVES_3);
        assertEquals(18, session.board().getMovesLeft());
    }

    @Test
    void permanentPerksSpendTokensAndRespectMaximum() {
        GameProgress progress = new GameProgress();
        progress.setPerkTokens(20);
        PersistentPerk perk = PersistentPerk.EXTRA_MOVES;
        assertTrue(progress.purchasePerk(perk));
        assertTrue(progress.purchasePerk(perk));
        assertTrue(progress.purchasePerk(perk));
        assertFalse(progress.purchasePerk(perk));
        assertEquals(perk.maxLevel(), progress.perkLevel(perk));
    }

    @Test
    void campaignContainsSequentialAuthoredZonesAndBosses() {
        List<LevelDefinition> levels = CampaignFactory.createCampaign();
        assertEquals(30, levels.size());
        for (int i = 0; i < levels.size(); i++) assertEquals(i + 1, levels.get(i).number());
        assertTrue(levels.stream().map(LevelDefinition::zone).distinct().count() >= 6);
        assertTrue(levels.stream().flatMap(level -> level.missions().stream()).anyMatch(spec -> spec.kind() == MissionSpec.Kind.DELIVERY));
        assertTrue(levels.stream().flatMap(level -> level.missions().stream()).anyMatch(spec -> spec.kind() == MissionSpec.Kind.BOSS));
    }
}
