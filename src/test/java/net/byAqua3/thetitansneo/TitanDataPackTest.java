package net.byAqua3.thetitansneo;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import net.byAqua3.thetitansneo.loader.TheTitansNeoDamageTypes;
import net.byAqua3.thetitansneo.loader.TheTitansNeoEnchantments;
import net.minecraft.server.MinecraftServer;
import net.neoforged.testframework.junit.EphemeralTestServerProvider;

@ExtendWith(EphemeralTestServerProvider.class)
class TitanDataPackTest {
	@Test
	void combatRegistriesLoad(MinecraftServer server) {
		var registries = server.registryAccess();
		assertNotNull(registries.holderOrThrow(TheTitansNeoDamageTypes.TITAN_SPIRIT_ATTACK));
		assertNotNull(registries.holderOrThrow(TheTitansNeoDamageTypes.TITAN_ATTACK));
		assertNotNull(registries.holderOrThrow(TheTitansNeoEnchantments.KNOCK_UP));
		assertNotNull(registries.holderOrThrow(TheTitansNeoEnchantments.TITAN_KILLER));
	}
}
