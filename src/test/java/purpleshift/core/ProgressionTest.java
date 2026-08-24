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
        assertEquals(60, levels.size());
        for (int i = 0; i < levels.size(); i++) assertEquals(i + 1, levels.get(i).number());
        assertTrue(levels.stream().map(LevelDefinition::zone).distinct().count() >= 12);
        assertTrue(levels.stream().flatMap(level -> level.missions().stream()).anyMatch(spec -> spec.kind() == MissionSpec.Kind.DELIVERY));
        assertTrue(levels.stream().flatMap(level -> level.missions().stream()).anyMatch(spec -> spec.kind() == MissionSpec.Kind.BOSS));
        assertTrue(levels.stream().flatMap(level -> level.obstacles().stream()).anyMatch(plan -> plan.type() == ObstacleType.PORTAL));
        assertTrue(levels.stream().flatMap(level -> level.obstacles().stream()).anyMatch(plan -> plan.type() == ObstacleType.TAPE_GENERATOR));
        assertTrue(levels.stream().flatMap(level -> level.obstacles().stream()).anyMatch(plan -> plan.type() == ObstacleType.TRASH_COMPACTOR));
    }

    @Test
    void perfectRewardCanOnlyBeClaimedOnce() {
        GameProgress progress = new GameProgress();
        progress.recordVictory(1, 2000, 20, 0, false, false, 3);
        int credits = progress.supplyCredits();
        int hammers = progress.boosterCount(BoosterType.HAMMER);
        progress.recordVictory(1, 2500, 20, 0, false, false, 3);
        assertEquals(credits + 75, progress.supplyCredits());
        assertEquals(hammers, progress.boosterCount(BoosterType.HAMMER));
        assertEquals(1, progress.perfectLevels());
    }

    @Test
    void baseUpgradesRoutesAndThemesUsePersistentEconomy() {
        GameProgress progress = new GameProgress();
        progress.setSupplyCredits(1000);
        assertTrue(progress.purchaseBaseUpgrade(BaseUpgrade.CONTROL_ROOM));
        assertEquals(1, progress.baseLevel(BaseUpgrade.CONTROL_ROOM));
        progress.addRoutePoint(StoryRoute.PEOPLE);
        progress.addRoutePoint(StoryRoute.PEOPLE);
        progress.addRoutePoint(StoryRoute.STORM);
        assertEquals(StoryRoute.PEOPLE, progress.dominantRoute());
        assertTrue(progress.unlockTheme(CosmeticTheme.NIGHT_SHIFT));
        progress.setSelectedTheme(CosmeticTheme.NIGHT_SHIFT);
        assertEquals(CosmeticTheme.NIGHT_SHIFT, progress.selectedTheme());
    }

    @Test
    void challengeGenerationIsStableForSameDate() {
        java.time.LocalDate date = java.time.LocalDate.of(2026, 8, 24);
        LevelDefinition first = WeeklyChallengeFactory.create(date);
        LevelDefinition second = WeeklyChallengeFactory.create(date);
        assertEquals(first, second);
        assertEquals(ExpeditionFactory.create(date, 4), ExpeditionFactory.create(date, 4));
    }

    @Test
    void everyCampaignDefinitionBuildsAPlayableBoard() {
        for (LevelDefinition level : CampaignFactory.createCampaign()) {
            Board board = new Board(8, 8, level.number() * 97L);
            board.configure(level);
            assertTrue(board.hasPossibleMoves(), "Уровень " + level.number());
            assertTrue(board.findMatches().remove().isEmpty(), "Стартовый каскад на уровне " + level.number());
        }
    }

    @Test
    void routeChoiceChangesLateLevelRules() {
        LevelDefinition base = CampaignFactory.createCampaign().get(38);
        LevelDefinition order = RouteVariantFactory.apply(base, StoryRoute.ORDER);
        LevelDefinition storm = RouteVariantFactory.apply(base, StoryRoute.STORM);
        assertNotEquals(order.modifier(), storm.modifier());
        assertTrue(order.story().contains("Порядка"));
        assertTrue(storm.story().contains("Шторма"));
    }
}
