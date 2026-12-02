package hema.survive;

import hema.survive.Body.BodyPayload;
import hema.survive.Body.BodyTick;
import net.fabricmc.api.ModInitializer;

import net.minecraft.util.Identifier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Survive implements ModInitializer {
	public static final String MOD_ID = "survive";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public static Identifier id(String path) {
		return Identifier.of(MOD_ID, path);
	}
	@Override
	public void onInitialize() {
		Thirst.init();
		ThirstPayload.register();
		SurvivalTick.register();
		Command.register();
		SurviveItems.init();
		ModEffects.init();
		ModSounds.init();
		HandRestrictions.register();
		BodyData.init();
		BodyPayload.register();
		BodyTick.register();
		KnifePayload.register();
		AmputatingKnife.register();
		GrapplePayloads.register();
		Grapple.register();

	}

}
