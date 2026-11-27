package com.pkoka5.ironmanbankarchitect.simulate;

/** Fixed inputs for the proposed long-term cleanup-review benchmark. */
final class CleanupReviewBenchmarkProtocol
{
	static final String VERSION = "2";
	static final long[] SEEDS = {20260718L, 314159265L, 271828182L};
	static final int BANKS_PER_SEED = 200;
	static final int MIN_ITEMS = 6;
	static final int MAX_ITEMS = 120;
	/** Of the registry with line endings normalised to LF, so every checkout agrees. */
	static final String REGISTRY_SHA256 =
		"3227bad6c8d39e26e16e70142f101fd610c8ee2c88d72fbcf6299c01b74022ad";

	private CleanupReviewBenchmarkProtocol()
	{
	}
}
