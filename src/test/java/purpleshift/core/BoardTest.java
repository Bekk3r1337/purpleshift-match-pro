package purpleshift.core;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BoardTest {
    private static final TileType[] PALETTE = {
            TileType.GOFRA, TileType.PURPLE_BOX, TileType.BARCODE,
            TileType.ROHLYA, TileType.VEST, TileType.FORM
    };

    @Test
    void generatedBoardStartsStableAndPlayable() {
        for (int seed = 0; seed < 40; seed++) {
            Board board = new Board(8, 8, seed);
            Board.MatchResult result = board.findMatches();
            assertTrue(result.remove().isEmpty());
            assertTrue(result.specialSpawns().isEmpty());
            assertTrue(board.hasPossibleMoves());
        }
    }

    @Test
    void invalidSwapReturnsTilesAndDoesNotSpendMove() {
        Board board = cleanBoard();
        board.setMoves(12);
        TileType first = board.get(0, 0);
        TileType second = board.get(0, 1);
        assertFalse(board.swap(0, 0, 0, 1));
        assertEquals(first, board.get(0, 0));
        assertEquals(second, board.get(0, 1));
        assertEquals(12, board.getMovesLeft());
    }

    @Test
    void validSwapCreatesMatchAndSpendsOneMove() {
        Board board = cleanBoard();
        board.setTileForTesting(0, 0, TileType.GOFRA);
        board.setTileForTesting(0, 1, TileType.GOFRA);
        board.setTileForTesting(0, 2, TileType.BARCODE);
        board.setTileForTesting(1, 2, TileType.GOFRA);
        board.setMoves(10);

        assertTrue(board.swap(0, 2, 1, 2));
        assertEquals(9, board.getMovesLeft());
        assertEquals(3, board.findMatches().remove().size());
    }

    @Test
    void fourFiveAndIntersectionCreateExpectedSpecials() {
        Board four = cleanBoard();
        for (int c = 0; c < 4; c++) four.setTileForTesting(0, c, TileType.GOFRA);
        assertTrue(four.findMatches().specialSpawns().containsValue(TileType.LINE_HORIZONTAL));

        Board five = cleanBoard();
        for (int c = 0; c < 5; c++) five.setTileForTesting(0, c, TileType.GOFRA);
        assertTrue(five.findMatches().specialSpawns().containsValue(TileType.MEGA_CORE));

        Board cross = cleanBoard();
        for (int c = 1; c <= 3; c++) cross.setTileForTesting(2, c, TileType.GOFRA);
        for (int r = 1; r <= 3; r++) cross.setTileForTesting(r, 2, TileType.GOFRA);
        assertEquals(TileType.BOMB, cross.findMatches().specialSpawns().get(new Position(2, 2)));
    }

    @Test
    void everySpecialPairActivates() {
        List<TileType> specials = List.of(TileType.LINE_HORIZONTAL, TileType.LINE_VERTICAL, TileType.BOMB, TileType.MEGA_CORE);
        for (int i = 0; i < specials.size(); i++) {
            for (int j = i; j < specials.size(); j++) {
                Board board = cleanBoard();
                board.setTileForTesting(3, 3, specials.get(i));
                board.setTileForTesting(3, 4, specials.get(j));
                board.setMoves(5);
                assertTrue(board.swap(3, 3, 3, 4), specials.get(i) + "+" + specials.get(j));
                Board.MatchResult result = board.findMatches();
                assertFalse(result.remove().isEmpty(), specials.get(i) + "+" + specials.get(j));
                assertTrue(board.previewExpandedRemoval(result).size() >= result.remove().size());
                assertEquals(4, board.getMovesLeft());
            }
        }
    }

    @Test
    void megaWithBasicRemovesEveryTileOfTargetColor() {
        Board board = cleanBoard();
        board.setTileForTesting(3, 3, TileType.MEGA_CORE);
        board.setTileForTesting(3, 4, TileType.PURPLE_BOX);
        board.setTileForTesting(6, 6, TileType.PURPLE_BOX);
        assertTrue(board.swap(3, 3, 3, 4));
        Set<Position> remove = board.findMatches().remove();
        assertTrue(remove.contains(new Position(6, 6)));
        assertTrue(remove.size() >= 2);
    }

    @Test
    void chainExplosionExpandsBeforeAnimationAndScoring() {
        Board board = cleanBoard();
        board.setTileForTesting(3, 3, TileType.BOMB);
        Board.MatchResult result = new Board.MatchResult(Set.of(new Position(3, 3)), java.util.Map.of());
        Set<Position> expanded = board.previewExpandedRemoval(result);
        assertEquals(9, expanded.size());
        Board.ApplyInfo info = board.applyMatchResult(result, 1.0);
        assertEquals(9, info.removedPositions().size());
        assertEquals(90, info.scoreGained());
    }

    @Test
    void iceAndDamagedBoxesNeedTheirConfiguredHits() {
        Board ice = cleanBoard();
        ice.setObstacleForTesting(0, 1, ObstacleType.ICE, 2);
        for (int c = 0; c < 3; c++) ice.setTileForTesting(0, c, TileType.GOFRA);
        Board.ApplyInfo first = ice.applyMatchResult(ice.findMatches(), 1);
        assertEquals(1, ice.getObstacleHealth(0, 1));
        assertEquals(TileType.GOFRA, ice.get(0, 1));
        assertTrue(first.obstaclesCleared().isEmpty());
        for (int c = 0; c < 3; c++) ice.setTileForTesting(0, c, TileType.GOFRA);
        Board.ApplyInfo second = ice.applyMatchResult(ice.findMatches(), 1);
        assertEquals(ObstacleType.NONE, ice.getObstacle(0, 1));
        assertEquals(1, second.obstaclesCleared().get(ObstacleType.ICE));

        Board box = cleanBoard();
        box.setObstacleForTesting(1, 1, ObstacleType.DAMAGED_BOX, 2);
        for (int c = 0; c < 3; c++) box.setTileForTesting(0, c, TileType.VEST);
        box.applyMatchResult(box.findMatches(), 1);
        assertEquals(1, box.getObstacleHealth(1, 1));
    }

    @Test
    void deliveryCrateIsCollectedAtBottom() {
        Board board = cleanBoard();
        board.setTileForTesting(7, 4, TileType.DELIVERY_CRATE);
        Board.FallStep step = board.settle();
        assertEquals(List.of(new Position(7, 4)), step.deliveries());
        assertNotNull(board.get(7, 4));
    }

    @Test
    void cascadeResolutionTerminatesWithFullPlayableBoard() {
        Board board = cleanBoard();
        for (int c = 0; c < 3; c++) board.setTileForTesting(0, c, TileType.FORM);
        int depth = 0;
        while (depth < 30) {
            Board.MatchResult result = board.findMatches();
            if (result.remove().isEmpty() && result.specialSpawns().isEmpty()) break;
            board.applyMatchResult(result, 1);
            board.settle();
            depth++;
        }
        assertTrue(depth > 0 && depth < 30);
        for (int r = 0; r < 8; r++) for (int c = 0; c < 8; c++) assertNotNull(board.get(r, c));
        if (!board.hasPossibleMoves()) board.shuffleUntilPlayable();
        assertTrue(board.hasPossibleMoves());
        assertTrue(board.findMatches().remove().isEmpty());
    }

    @Test
    void shuffleAlwaysReturnsStablePlayableField() {
        Board board = cleanBoard();
        board.shuffleUntilPlayable();
        assertTrue(board.hasPossibleMoves());
        assertTrue(board.findMatches().remove().isEmpty());
    }

    @Test
    void newSolidObstaclesTakeConfiguredDamage() {
        Board board = cleanBoard();
        board.setObstacleForTesting(1, 1, ObstacleType.TRASH_COMPACTOR, 3);
        for (int c = 0; c < 3; c++) board.setTileForTesting(0, c, TileType.VEST);
        board.applyMatchResult(board.findMatches(), 1);
        assertEquals(2, board.getObstacleHealth(1, 1));
        assertNull(board.get(1, 1));
    }

    @Test
    void portalsAndUnstableCellsAreNonBlockingFloorEffects() {
        assertFalse(ObstacleType.PORTAL.blocksSwap());
        assertFalse(ObstacleType.PORTAL.blocksGravity());
        assertTrue(ObstacleType.PORTAL.isFloorEffect());
        assertTrue(ObstacleType.UNSTABLE_CELL.isFloorEffect());
        assertFalse(ObstacleType.TAPE_GENERATOR.isFloorEffect());
    }

    private Board cleanBoard() {
        Board board = new Board(8, 8, 1234L);
        board.clearForTesting();
        for (int r = 0; r < 8; r++) {
            for (int c = 0; c < 8; c++) board.setTileForTesting(r, c, PALETTE[(r * 2 + c) % PALETTE.length]);
        }
        return board;
    }
}
