package com.pkoka5.ironmanbankarchitect.organize;

import java.util.*;
import java.util.List;



/** Maps tags to main and nine bank tabs. Missing tags use the cleanup destination, or the last tab. Parsing ignores unknown keys, keeps the first duplicate and expands legacy category keys. */
public final class BankLayoutPlan
{
	/** The main section plus the nine tabs the bank can hold. */
	public static final int DESTINATION_COUNT = 10;

	/** The main section is not a tab, so it is always the first destination. */
	public static final int MAIN_DESTINATION_INDEX = 0;

	/** Tags the player did not place land with the unsorted items. */
	public static final String FALLBACK_TAG_KEY = "cleanup";

	private static final String DESTINATION_SEPARATOR = "|";
	private static final String TAG_SEPARATOR = "+";
	private static final String LEGACY_SEPARATOR = ",";
	private static final String KEEP_ORDER = "~keep";
	private static final String AMMO_TAG = "~ammo-tag", AMMO_DROPS = "~ammo-drops";
	// Sections after the ten destinations; older versions read only the first ten parts.
	private static final String CUSTOM_SECTION = "~custom", DELETED_SECTION = "~deleted";
	public static final int MAX_CATEGORY_NAME = 32;

	private final List<List<String>> destinations;
	private final int currentOrder;
	private final Boolean ammoUsesAssignedTag;
	/** Player-created categories by key, in creation order. */
	private final Map<String, String> custom;
	/** Deleted bundled categories, plus retired custom keys so their items keep going to cleanup. */
	private final Set<String> deleted;

	private BankLayoutPlan(List<List<String>> destinations)
	{
		this(destinations, 0);
	}

	private BankLayoutPlan(List<List<String>> destinations, int currentOrder)
	{
		this(destinations, currentOrder, null);
	}

	private BankLayoutPlan(List<List<String>> destinations, int currentOrder, Boolean ammoUsesAssignedTag)
	{
		this(destinations, currentOrder, ammoUsesAssignedTag, Collections.emptyMap(), Collections.emptySet());
	}

	private BankLayoutPlan(List<List<String>> destinations, int currentOrder, Boolean ammoUsesAssignedTag,
		Map<String, String> custom, Set<String> deleted)
	{
		List<List<String>> copy = new ArrayList<>(destinations.size());
		for (List<String> destination : destinations)
		{
			copy.add(Collections.unmodifiableList(new ArrayList<>(destination)));
		}

		this.destinations = Collections.unmodifiableList(copy);
		this.currentOrder = currentOrder;
		this.ammoUsesAssignedTag = ammoUsesAssignedTag;
		this.custom = Collections.unmodifiableMap(new LinkedHashMap<>(custom));
		this.deleted = Collections.unmodifiableSet(new LinkedHashSet<>(deleted));
	}

	/** The same categories with other placements. */
	private BankLayoutPlan with(List<List<String>> destinations, int currentOrder, Boolean ammoUsesAssignedTag)
	{
		return new BankLayoutPlan(destinations, currentOrder, ammoUsesAssignedTag, custom, deleted);
	}

	/** Every category this plan offers: bundled ones not deleted, then the player's own. */
	public List<BankTag> tags()
	{
		List<BankTag> tags = new ArrayList<>();
		for (BankTag tag : BankTags.all()) if (!deleted.contains(tag.getKey())) tags.add(tag);
		custom.forEach((key, name) -> tags.add(new BankTag(key, name, key)));
		return tags;
	}

	/** A live category of this plan, or null when the key is deleted or unknown. */
	public BankTag tag(String tagKey)
	{
		if (custom.containsKey(tagKey)) return new BankTag(tagKey, custom.get(tagKey), tagKey);
		return BankTags.isKnown(tagKey) && !deleted.contains(tagKey) ? BankTags.byKey(tagKey) : null;
	}

	public boolean isDeleted(String tagKey) { return deleted.contains(tagKey); }

	/** Deleted bundled categories, which can be restored. */
	public List<BankTag> deletedTags()
	{
		List<BankTag> tags = new ArrayList<>();
		for (BankTag tag : BankTags.all()) if (deleted.contains(tag.getKey())) tags.add(tag);
		return tags;
	}

	public BankLayoutPlan withCustomTag(String name, int destinationIndex)
	{
		requireDestinationIndex(destinationIndex);
		String clean = validName(name, null);
		int number = 1;
		while (custom.containsKey("custom-" + number) || deleted.contains("custom-" + number)) number++;
		String key = "custom-" + number;
		if (!BankTags.isCustom(key)) throw new IllegalArgumentException("Too many custom categories.");
		Map<String, String> created = new LinkedHashMap<>(custom);
		created.put(key, clean);
		List<List<String>> updated = mutableCopy();
		updated.get(destinationIndex).add(key);
		return new BankLayoutPlan(updated, currentOrder, ammoUsesAssignedTag, created, deleted);
	}

	public BankLayoutPlan withTagRenamed(String tagKey, String name)
	{
		if (!custom.containsKey(tagKey)) throw new IllegalArgumentException("Only your own categories can be renamed.");
		String clean = validName(name, tagKey);
		if (clean.equals(custom.get(tagKey))) return this;
		Map<String, String> renamed = new LinkedHashMap<>(custom);
		renamed.put(tagKey, clean);
		return new BankLayoutPlan(destinations, currentOrder, ammoUsesAssignedTag, renamed, deleted);
	}

	/** Removes a category; the blueprint sends everything that would have been in it to cleanup. */
	public BankLayoutPlan withTagDeleted(String tagKey)
	{
		if (FALLBACK_TAG_KEY.equals(tagKey) || BankTags.isOptional(tagKey) || tag(tagKey) == null)
			throw new IllegalArgumentException("This category cannot be deleted: " + tagKey);
		List<List<String>> updated = mutableCopy();
		for (List<String> destination : updated) destination.remove(tagKey);
		Map<String, String> remaining = new LinkedHashMap<>(custom);
		remaining.remove(tagKey);
		Set<String> removed = new LinkedHashSet<>(deleted);
		removed.add(tagKey);
		return new BankLayoutPlan(updated, currentOrder, "ammunition".equals(tagKey) ? null : ammoUsesAssignedTag, remaining, removed);
	}

	public BankLayoutPlan withTagRestored(String tagKey, int destinationIndex)
	{
		requireDestinationIndex(destinationIndex);
		if (!deleted.contains(tagKey) || !BankTags.isKnown(tagKey)) throw new IllegalArgumentException("Not a deleted category: " + tagKey);
		Set<String> restored = new LinkedHashSet<>(deleted);
		restored.remove(tagKey);
		List<List<String>> updated = mutableCopy();
		updated.get(destinationIndex).add(tagKey);
		return new BankLayoutPlan(updated, currentOrder, ammoUsesAssignedTag, custom, restored);
	}

	/** The preset's placement with every bundled category back; the player's own join the cleanup tab. */
	public BankLayoutPlan withDefaultPlacement(BankPreset preset)
	{
		Set<String> retired = new LinkedHashSet<>();
		for (String key : deleted) if (BankTags.isCustom(key)) retired.add(key);
		return new BankLayoutPlan(defaultFor(preset).destinations, 0, null, custom, retired).completedFor(preset);
	}

	private String validName(String name, String ownKey)
	{
		String clean = name == null ? "" : name.trim().replaceAll("\\s+", " ");
		if (clean.isEmpty()) throw new IllegalArgumentException("Enter a name for the category.");
		if (clean.length() > MAX_CATEGORY_NAME)
			throw new IllegalArgumentException("Use at most " + MAX_CATEGORY_NAME + " characters.");
		List<BankTag> taken = tags();
		taken.addAll(deletedTags());
		for (BankTag tag : taken)
			if (!tag.getKey().equals(ownKey) && tag.getName().equalsIgnoreCase(clean))
				throw new IllegalArgumentException("A category called " + tag.getName() + " already exists.");
		return clean;
	}

	public boolean keepsCurrentOrder(int destinationIndex)
	{
		requireDestinationIndex(destinationIndex);
		return (currentOrder & (1 << destinationIndex)) != 0;
	}

	public boolean hasCurrentOrder() { return currentOrder != 0; }

	public BankLayoutPlan withCurrentOrder(int destinationIndex, boolean keep)
	{
		requireDestinationIndex(destinationIndex);
		int changed = keep ? currentOrder | (1 << destinationIndex) : currentOrder & ~(1 << destinationIndex);
		return changed == currentOrder ? this : with(destinations, changed, ammoUsesAssignedTag);
	}

	/** Old plans retain their numeric rule; whole-tab moves freeze the existing choice. */
	public boolean ammoUsesAssignedTag(BankPreset preset)
	{
		return ammoUsesAssignedTag != null ? ammoUsesAssignedTag
			: destinationOf("ammunition") != defaultFor(preset).destinationOf("ammunition");
	}

	public static int destinationAfterMove(int index, int from, int to)
	{
		requireDestinationIndex(index);
		requireDestinationIndex(from);
		requireDestinationIndex(to);
		if (index == from) return to;
		if (from < to && index > from && index <= to) return index - 1;
		if (from > to && index >= to && index < from) return index + 1;
		return index;
	}

	/** Insert a whole destination, preserving its tags and guidance preference. */
	public BankLayoutPlan withDestinationMoved(int from, int to, BankPreset preset)
	{
		requireDestinationIndex(from);
		requireDestinationIndex(to);
		Objects.requireNonNull(preset, "preset");
		if (from == to) return this;
		List<List<String>> moved = emptyDestinations();
		int keep = 0;
		for (int index = 0; index < DESTINATION_COUNT; index++)
		{
			int target = destinationAfterMove(index, from, to);
			moved.set(target, destinations.get(index));
			if (keepsCurrentOrder(index)) keep |= 1 << target;
		}
		return with(moved, keep, ammoUsesAssignedTag(preset));
	}

	/**
	 * The preset's own arrangement: each category's tags together, on the
	 * destination that category occupies in the preset.
	 */
	public static BankLayoutPlan defaultFor(BankPreset preset)
	{
		Objects.requireNonNull(preset, "preset");
		if (preset.getType() == BankPresetType.MAIN)
		{
			return parse(preset, "frequently-used+currency|runes+teleports|gear+ammunition|potions+food+potion-doses"
				+ "|grimy-herbs+clean-herbs+herb-seeds+seeds+unfinished-potions+secondaries+herblore-other+produce"
				+ "|tools+skilling-outfits+containers|raw-resources+gems+ammo-components|boss-loot+loot-ammunition+alch"
				+ "|clues+cosmetics+collection-log|cleanup+quest-items");
		}

		List<List<String>> destinations = emptyDestinations();
		List<BankCategory> categories = preset.getCategories();
		for (int index = 0; index < categories.size() && index < DESTINATION_COUNT; index++)
		{
			for (BankTag tag : BankTags.forCategory(categories.get(index).getKey()))
			{
				destinations.get(index).add(tag.getKey());
			}
		}

		return new BankLayoutPlan(destinations);
	}

	/** The stored plan, completed against the preset so every tag has a home. */
	public static BankLayoutPlan parse(BankPreset preset, String serialized)
	{
		Objects.requireNonNull(preset, "preset");

		if (serialized == null || serialized.trim().isEmpty())
		{
			return defaultFor(preset);
		}

		return serialized.contains(DESTINATION_SEPARATOR)
			? parsePlan(preset, serialized) : parseLegacyOrder(preset, serialized);
	}

	/** Every destination, in bank order, each holding its tag keys in layout order. */
	public List<List<String>> getDestinations()
	{
		return destinations;
	}

	/** The tag keys assigned to one destination, in layout order. */
	public List<String> getTagKeys(int destinationIndex)
	{
		return destinations.get(destinationIndex);
	}

	/** The destination holding a tag, or -1 when the key is not in the plan. */
	public int destinationOf(String tagKey)
	{
		for (int index = 0; index < destinations.size(); index++)
		{
			if (destinations.get(index).contains(tagKey))
			{
				return index;
			}
		}

		return -1;
	}

	/**
	 * The same plan with one tag moved to a destination, appended after whatever
	 * that destination already holds. Moving a tag to where it already is leaves
	 * the plan untouched, so a redundant click does not quietly reorder the
	 * destination the player was looking at.
	 */
	public BankLayoutPlan withTagAt(String tagKey, int destinationIndex)
	{
		Objects.requireNonNull(tagKey, "tagKey");
		requireDestinationIndex(destinationIndex);

		if (destinationOf(tagKey) == destinationIndex)
		{
			return this;
		}

		List<List<String>> updated = mutableCopy();
		for (List<String> destination : updated)
		{
			destination.remove(tagKey);
		}
		updated.get(destinationIndex).add(tagKey);
		return with(updated, currentOrder, "ammunition".equals(tagKey) ? null : ammoUsesAssignedTag);
	}

	public BankLayoutPlan withoutOptionalTag(String tagKey)
	{
		if (!BankTags.isOptional(tagKey)) throw new IllegalArgumentException("Not an optional tag");
		if (destinationOf(tagKey) < 0) return this;
		List<List<String>> updated = mutableCopy();
		for (List<String> destination : updated) destination.remove(tagKey);
		return with(updated, currentOrder, ammoUsesAssignedTag);
	}

	/**
	 * The same plan with a tag shifted within its own destination, which decides
	 * the order the tags appear in on that tab. A shift past either end is
	 * ignored rather than rejected, so pressing the button at the top of a list
	 * does nothing instead of erroring.
	 */
	public BankLayoutPlan withTagShifted(String tagKey, int offset)
	{
		Objects.requireNonNull(tagKey, "tagKey");

		int destinationIndex = destinationOf(tagKey);
		if (destinationIndex < 0 || offset == 0)
		{
			return this;
		}

		List<List<String>> updated = mutableCopy();
		List<String> destination = updated.get(destinationIndex);
		int from = destination.indexOf(tagKey);
		int to = from + offset;
		if (to < 0 || to >= destination.size())
		{
			return this;
		}

		destination.remove(from);
		destination.add(to, tagKey);
		return with(updated, currentOrder, ammoUsesAssignedTag);
	}

	/** True when this plan is the preset's own arrangement. */
	public boolean isDefault(BankPreset preset)
	{
		return currentOrder == 0 && custom.isEmpty() && deleted.isEmpty()
			&& destinations.equals(defaultFor(preset).destinations) && !ammoUsesAssignedTag(preset);
	}

	/**
	 * The same plan with every known tag placed somewhere.
	 *
	 * <p>Editing can leave a tag unplaced, and a stored plan can predate a tag
	 * that has since been added. Either way its items still have to go somewhere,
	 * so the remainder joins the fallback destination on the same terms as when a
	 * plan is first read.</p>
	 */
	public BankLayoutPlan completedFor(BankPreset preset)
	{
		Objects.requireNonNull(preset, "preset");

		Set<String> placed = new LinkedHashSet<>();
		for (List<String> destination : destinations)
		{
			placed.addAll(destination);
		}

		List<List<String>> completed = withRemainder(preset, mutableCopy(), placed, custom.keySet(), deleted);
		return completed.equals(destinations) ? this : with(completed, currentOrder, ammoUsesAssignedTag);
	}

	public String serialize()
	{
		StringBuilder builder = new StringBuilder();
		// Separators are placed by position, never by whether anything has been
		// written yet: an empty leading destination has to leave its marker or
		// reading the plan back shifts every later destination one place up.
		for (int destinationIndex = 0; destinationIndex < destinations.size(); destinationIndex++)
		{
			if (destinationIndex > 0)
			{
				builder.append(DESTINATION_SEPARATOR);
			}
			List<String> destination = new ArrayList<>(destinations.get(destinationIndex));
			if (ammoUsesAssignedTag != null && destination.contains("ammunition"))
				destination.add(0, ammoUsesAssignedTag ? AMMO_TAG : AMMO_DROPS);
			if (keepsCurrentOrder(destinationIndex)) destination.add(0, KEEP_ORDER);
			builder.append(String.join(TAG_SEPARATOR, destination));
		}
		if (!custom.isEmpty())
		{
			// Names are Base64 so no profile, share-code or plan separator can appear in them.
			builder.append(DESTINATION_SEPARATOR).append(CUSTOM_SECTION);
			custom.forEach((key, name) -> builder.append(TAG_SEPARATOR).append(key).append(TAG_SEPARATOR)
				.append(Base64.getUrlEncoder().withoutPadding().encodeToString(name.getBytes(java.nio.charset.StandardCharsets.UTF_8))));
		}
		if (!deleted.isEmpty()) builder.append(DESTINATION_SEPARATOR).append(DELETED_SECTION)
			.append(TAG_SEPARATOR).append(String.join(TAG_SEPARATOR, deleted));

		return builder.toString();
	}

	private static BankLayoutPlan parsePlan(BankPreset preset, String serialized)
	{
		Set<String> placed = new LinkedHashSet<>();
		List<List<String>> destinations = emptyDestinations();
		int currentOrder = 0;
		Boolean ammoUsesAssignedTag = null;

		String[] parts = serialized.split("\\" + DESTINATION_SEPARATOR, -1);
		Map<String, String> custom = new LinkedHashMap<>();
		Set<String> deleted = new LinkedHashSet<>();
		for (int index = DESTINATION_COUNT; index < parts.length; index++)
		{
			String[] fields = parts[index].split("\\" + TAG_SEPARATOR);
			if (CUSTOM_SECTION.equals(fields[0]))
				for (int field = 1; field + 1 < fields.length; field += 2)
				{
					String name = decodeName(fields[field + 1]);
					if (BankTags.isCustom(fields[field]) && name != null) custom.put(fields[field], name);
				}
			else if (DELETED_SECTION.equals(fields[0]))
				for (int field = 1; field < fields.length; field++)
					if ((BankTags.isKnown(fields[field]) || BankTags.isCustom(fields[field]))
						&& !FALLBACK_TAG_KEY.equals(fields[field]) && !BankTags.isOptional(fields[field])) deleted.add(fields[field]);
		}
		custom.keySet().removeAll(deleted);
		for (int index = 0; index < parts.length && index < DESTINATION_COUNT; index++)
		{
			for (String key : parts[index].split("\\" + TAG_SEPARATOR))
			{
				if (AMMO_TAG.equals(key.trim()) || AMMO_DROPS.equals(key.trim()))
				{
					if (ammoUsesAssignedTag == null) ammoUsesAssignedTag = AMMO_TAG.equals(key.trim());
					continue;
				}
				if (KEEP_ORDER.equals(key.trim())) currentOrder |= 1 << index;
				for (String tagKey : custom.containsKey(key.trim()) ? Collections.singletonList(key.trim()) : tagKeysFor(key.trim()))
				{
					if (!deleted.contains(tagKey) && placed.add(tagKey))
					{
						destinations.get(index).add(tagKey);
					}
				}
			}
		}

		return new BankLayoutPlan(withRemainder(preset, destinations, placed, custom.keySet(), deleted),
			currentOrder, ammoUsesAssignedTag, custom, deleted);
	}

	private static String decodeName(String encoded)
	{
		try
		{
			String name = new String(Base64.getUrlDecoder().decode(encoded), java.nio.charset.StandardCharsets.UTF_8).trim();
			return name.isEmpty() || name.length() > MAX_CATEGORY_NAME ? null : name;
		}
		catch (IllegalArgumentException damaged)
		{
			return null;
		}
	}

	/**
	 * Reads the older comma-separated order, where the arrangement was only a
	 * sequence and each category occupied a destination of its own.
	 */
	private static BankLayoutPlan parseLegacyOrder(BankPreset preset, String serialized)
	{
		Set<String> placed = new LinkedHashSet<>();
		List<List<String>> destinations = emptyDestinations();

		int destinationIndex = 0;
		for (String key : serialized.split(LEGACY_SEPARATOR))
		{
			if (destinationIndex >= DESTINATION_COUNT)
			{
				break;
			}
			boolean placedAny = false;
			for (String tagKey : tagKeysFor(key.trim()))
			{
				if (placed.add(tagKey))
				{
					destinations.get(destinationIndex).add(tagKey);
					placedAny = true;
				}
			}
			if (placedAny)
			{
				destinationIndex++;
			}
		}

		return new BankLayoutPlan(withRemainder(preset, destinations, placed, Collections.emptySet(), Collections.emptySet()));
	}

	/**
	 * The tags a stored key stands for. A tag key stands for itself; a category
	 * key from a plan written before tags existed stands for all of its tags, so
	 * an upgraded plan keeps every bundle where the player had put it.
	 */
	private static List<String> tagKeysFor(String key)
	{
		if (BankTags.isKnown(key))
		{
			return Collections.singletonList(key);
		}

		List<BankTag> tags = BankTags.forCategory(key);
		if (tags.isEmpty())
		{
			return Collections.emptyList();
		}

		List<String> keys = new ArrayList<>(tags.size());
		for (BankTag tag : tags)
		{
			keys.add(tag.getKey());
		}

		return keys;
	}

	/**
	 * Gives every tag the player did not place a defined home, so nothing drops
	 * out of the blueprint. Anything still loose joins the fallback tag's
	 * destination, or the last destination when the fallback tag is itself
	 * unplaced and so cannot point anywhere.
	 */
	private static List<List<String>> withRemainder(BankPreset preset,
		List<List<String>> destinations, Set<String> placed, Collection<String> custom, Set<String> deleted)
	{
		// New groups inherit the existing loot destination without moving saved choices.
		for (String added : new String[]{"loot-ammunition","alch"}) if (!placed.contains(added) && !deleted.contains(added))
			for (List<String> destination : destinations)
				if (destination.contains("boss-loot"))
				{
					destination.add(added.equals("loot-ammunition") ? destination.indexOf("boss-loot") + 1 : destination.size(), added);
					placed.add(added);
					break;
				}
		List<String> remainder = new ArrayList<>();
		for (BankCategory category : preset.getCategories())
		{
			for (BankTag tag : BankTags.forCategory(category.getKey()))
			{
				if (!placed.contains(tag.getKey()) && !deleted.contains(tag.getKey()))
				{
					remainder.add(tag.getKey());
				}
			}
		}
		for (String key : custom) if (!placed.contains(key)) remainder.add(key);
		if (remainder.isEmpty())
		{
			return destinations;
		}

		int fallbackIndex = DESTINATION_COUNT - 1;
		for (int index = 0; index < destinations.size(); index++)
		{
			if (destinations.get(index).contains(FALLBACK_TAG_KEY))
			{
				fallbackIndex = index;
				break;
			}
		}

		destinations.get(fallbackIndex).addAll(remainder);
		return destinations;
	}

	private static List<List<String>> emptyDestinations()
	{
		List<List<String>> destinations = new ArrayList<>(DESTINATION_COUNT);
		for (int index = 0; index < DESTINATION_COUNT; index++)
		{
			destinations.add(new ArrayList<String>());
		}

		return destinations;
	}

	private List<List<String>> mutableCopy()
	{
		List<List<String>> copy = new ArrayList<>(destinations.size());
		for (List<String> destination : destinations)
		{
			copy.add(new ArrayList<>(destination));
		}

		return copy;
	}

	private static void requireDestinationIndex(int destinationIndex)
	{
		if (destinationIndex < 0 || destinationIndex >= DESTINATION_COUNT)
		{
			throw new IllegalArgumentException("destinationIndex out of range: " + destinationIndex);
		}
	}
}
