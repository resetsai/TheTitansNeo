package net.byAqua3.thetitansneo.feature;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import net.byAqua3.thetitansneo.data.SavedDataSpawnedPos;
import net.byAqua3.thetitansneo.loader.TheTitansNeoFeatures;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

class TitanSpawnTest {
	@Test
	void longDistancesDoNotOverflowOrBlockSpawning() {
		var feature = TheTitansNeoFeatures.TITAN_SPAWN.get();
		assertEquals(65536.0F, feature.distanceToPos(BlockPos.ZERO, new BlockPos(65536, 0, 0)));
		assertEquals(50000.0F, feature.distanceToPos(BlockPos.ZERO, new BlockPos(30000, 0, 40000)));
		var history = new SavedDataSpawnedPos();
		history.recordSpawn(BlockPos.ZERO);
		assertFalse(history.hasNearby(new BlockPos(65536, 0, 0), 512));
		assertTrue(history.hasNearby(new BlockPos(511, 0, 0), 512));
		assertFalse(history.hasNearby(new BlockPos(512, 0, 0), 512));
	}

	@Test
	void nearbyChunksCannotReserveTheSameAreaConcurrently() throws Exception {
		var history = new SavedDataSpawnedPos();
		var start = new CountDownLatch(1);
		var attempts = new ArrayList<Future<Boolean>>();
		try (var workers = Executors.newFixedThreadPool(8)) {
			for (int i = 0; i < 8; i++) {
				BlockPos pos = new BlockPos(i * 16, 64, 0);
				attempts.add(workers.submit(() -> {
					start.await();
					return history.tryReserve(pos, 512);
				}));
			}
			start.countDown();
			int accepted = 0;
			for (var attempt : attempts) {
				if (attempt.get()) accepted++;
			}
			assertEquals(1, accepted);
		}
	}

	@Test
	void failedAndPendingSpawnsDoNotPersist() {
		var history = new SavedDataSpawnedPos();
		assertTrue(history.tryReserve(BlockPos.ZERO, 512));
		assertFalse(history.save(new CompoundTag(), null).contains("TitanSpawnedPos"));
		history.finishSpawn(BlockPos.ZERO, false);
		assertTrue(history.tryReserve(BlockPos.ZERO, 512));
		history.finishSpawn(BlockPos.ZERO, true);
		assertTrue(history.isDirty());
		var restored = SavedDataSpawnedPos.load(history.save(new CompoundTag(), null), null);
		assertFalse(restored.tryReserve(BlockPos.ZERO, 512));
	}

	@Test
	void trimmingKeepsTheMostRecentEightyPositions() {
		var history = new SavedDataSpawnedPos();
		for (int i = 0; i < 100; i++) {
			history.recordSpawn(new BlockPos(i, 0, 0));
		}
		var positions = history.getSpawnedPos();
		assertEquals(80, positions.size());
		assertEquals(new BlockPos(20, 0, 0), positions.getFirst());
		assertEquals(new BlockPos(99, 0, 0), positions.getLast());
	}
}
