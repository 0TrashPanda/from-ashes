package dev.trashpanda.fromashes.test;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;

final class Screenshots {
	private Screenshots() {
	}

	/** Everything runs, unless the environment variable ASHES_SCREENSHOTS names one class. */
	static boolean wanted(final Object test) {
		String only = System.getenv("ASHES_SCREENSHOTS");
		return only == null || only.isEmpty() || only.equals(test.getClass().getSimpleName());
	}

	/** Client tests start with the hearts, the hotbar and the hand hidden. */
	static void showHud(final ClientGameTestContext context, final boolean show) {
		context.runOnClient(client -> {
			if (client.gui.hud.isHidden() == show) {
				client.gui.hud.toggle();
			}
		});
	}
}
