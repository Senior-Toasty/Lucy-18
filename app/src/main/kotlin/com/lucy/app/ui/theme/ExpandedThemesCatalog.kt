package com.lucy.app.ui.theme

import com.lucy.app.ui.theme.MascotAccessory.*
import com.lucy.app.ui.theme.ParticleStyle.*
import com.lucy.app.ui.theme.ThemeAnimationStyle.*
import com.lucy.app.ui.theme.ThemeCategory.*

/**
 * Stage 10 expansion catalog: 210 genuinely unique, themed palettes spanning all 15 categories,
 * paired with distinct procedural animation geometries, speeds, angles, and mascot outfits.
 */
internal object ExpandedThemesCatalog {

    private val blueprints: List<ThemeBlueprint> = listOf(
        // ==========================================
        // 1. CORE (14 new themes)
        // ==========================================
        ThemeBlueprint("morning-slate", "Morning Slate", "Crisp editorial gray and cobalt daylight", CORE, false, 218f, 0.74f, 38f, 0.80f, 215f, 0.16f, VOLUMETRIC_RAYS, COINS, GLASSES, 22f, 1.1f, 0.9f, 0.9f, 12, false, 1),
        ThemeBlueprint("obsidian-ledger", "Obsidian Ledger", "Charcoal ink dark surfaces with warm gold", CORE, true, 42f, 0.88f, 196f, 0.72f, 220f, 0.14f, COINS_TUMBLE, COINS, STAR_PIN, -12f, 1.0f, 1.0f, 1.0f, 16, false, 1),
        ThemeBlueprint("copper-vault", "Copper Vault", "Burnished copper accents on ivory parchment", CORE, false, 24f, 0.78f, 182f, 0.65f, 32f, 0.30f, LUXURY_PRISM, SPARKLES, GLASSES, 35f, 1.2f, 1.1f, 0.85f, 12, true, 2),
        ThemeBlueprint("harbor-blue", "Harbor Blue", "Balanced maritime navy and crisp canvas", CORE, false, 206f, 0.78f, 164f, 0.70f, 206f, 0.25f, OCEAN_CAUSTICS, BUBBLES, NONE, 10f, 1.0f, 0.9f, 0.95f, 14, false, 1),
        ThemeBlueprint("graphite-amber", "Graphite Amber", "Deep graphite night with glowing amber pips", CORE, true, 36f, 0.90f, 210f, 0.76f, 218f, 0.12f, CYBER_CIRCUIT, SPARKLES, HEADSET, 0f, 1.2f, 0.9f, 1.1f, 15, true, 2),
        ThemeBlueprint("ivory-emerald", "Ivory Emerald", "Bright bone paper with confident jade", CORE, false, 154f, 0.74f, 44f, 0.82f, 48f, 0.24f, MINIMAL_RIPPLES, COINS, LEAF_PIN, 0f, 0.9f, 1.0f, 0.8f, 10, false, 1),
        ThemeBlueprint("midnight-ruby", "Midnight Ruby", "Velvet midnight navy with garnet red highlights", CORE, true, 348f, 0.84f, 45f, 0.86f, 236f, 0.24f, CELESTIAL_ORBITS, STARS, STAR_PIN, 18f, 1.1f, 1.1f, 0.9f, 14, true, 3),
        ThemeBlueprint("linen-teal", "Linen Teal", "Soft warm linen paired with deep seafoam", CORE, false, 174f, 0.74f, 26f, 0.76f, 42f, 0.26f, WATERCOLOR_WASH, BUBBLES, SCARF, -15f, 0.85f, 1.15f, 0.75f, 10, false, 1),
        ThemeBlueprint("silver-horizon", "Silver Horizon", "Cool pewter surfaces and bright periwinkle", CORE, false, 232f, 0.68f, 192f, 0.64f, 220f, 0.18f, VOLUMETRIC_RAYS, SPARKLES, GLASSES, 40f, 1.0f, 0.85f, 0.9f, 12, true, 2),
        ThemeBlueprint("deep-espresso", "Deep Espresso", "Roasted coffee dark canvas with caramel cream", CORE, true, 30f, 0.82f, 168f, 0.65f, 24f, 0.28f, FLUID_BOKEH, EMBERS, SCARF, 12f, 0.9f, 1.1f, 0.8f, 14, true, 2),
        ThemeBlueprint("citrine-daylight", "Citrine Daylight", "Warm buttercream canvas and sapphire notes", CORE, false, 48f, 0.86f, 222f, 0.78f, 50f, 0.34f, COINS_TUMBLE, COINS, STAR_PIN, 8f, 1.1f, 1.0f, 1.0f, 16, true, 3),
        ThemeBlueprint("steel-sapphire", "Steel Sapphire", "Precision slate dark mode with electric cobalt", CORE, true, 214f, 0.88f, 158f, 0.78f, 216f, 0.22f, GEOMETRIC_TESSELLATION, STARS, GLASSES, 30f, 1.3f, 0.9f, 1.0f, 16, true, 3),
        ThemeBlueprint("pearl-plum", "Pearl Plum", "Crisp alabaster cards with muted mulberry ink", CORE, false, 286f, 0.66f, 36f, 0.78f, 290f, 0.18f, MINIMAL_RIPPLES, SPARKLES, STAR_PIN, 0f, 1.0f, 1.0f, 0.85f, 11, true, 2),
        ThemeBlueprint("onyx-jade", "Onyx Jade", "Pure obsidian shadow with luminous imperial jade", CORE, true, 160f, 0.86f, 46f, 0.86f, 168f, 0.18f, LUXURY_PRISM, COINS, LEAF_PIN, -24f, 1.15f, 1.05f, 0.95f, 14, true, 4),

        // ==========================================
        // 2. NATURE (14 new themes)
        // ==========================================
        ThemeBlueprint("alpine-meadow", "Alpine Meadow", "Highland wildflower greens and sky mist", NATURE, false, 136f, 0.68f, 198f, 0.74f, 138f, 0.26f, BOTANICAL_DRIFT, SAKURA, LEAF_PIN, 14f, 1.0f, 1.1f, 0.9f, 16, false, 1),
        ThemeBlueprint("redwood-mist", "Redwood Mist", "Ancient sequoia bark dark mode with fern glow", NATURE, true, 142f, 0.74f, 28f, 0.82f, 146f, 0.24f, VOLUMETRIC_RAYS, SPARKLES, LEAF_PIN, -28f, 0.9f, 1.2f, 0.75f, 12, true, 2),
        ThemeBlueprint("bamboo-grove", "Bamboo Grove", "Zen bamboo chartreuse on fresh rice paper", NATURE, false, 96f, 0.72f, 162f, 0.68f, 94f, 0.26f, BOTANICAL_DRIFT, SPARKLES, LEAF_PIN, 20f, 1.1f, 0.95f, 0.85f, 15, false, 1),
        ThemeBlueprint("moss-canyon", "Moss Canyon", "Deep ravine emerald night with lichen amber", NATURE, true, 124f, 0.76f, 44f, 0.84f, 130f, 0.26f, WATERCOLOR_WASH, EMBERS, SCARF, 5f, 0.8f, 1.2f, 0.7f, 12, true, 3),
        ThemeBlueprint("terracotta-dune", "Terracotta Dune", "Sunbaked desert clay and sage scrubland", NATURE, false, 16f, 0.76f, 148f, 0.60f, 28f, 0.34f, VOLUMETRIC_RAYS, EMBERS, GLASSES, 48f, 1.0f, 1.0f, 0.8f, 12, true, 2),
        ThemeBlueprint("eucalyptus-dew", "Eucalyptus Dew", "Silvery eucalyptus daylight with mint drops", NATURE, false, 166f, 0.62f, 204f, 0.66f, 168f, 0.24f, MINIMAL_RIPPLES, BUBBLES, LEAF_PIN, 0f, 1.05f, 0.95f, 0.85f, 12, false, 1),
        ThemeBlueprint("fern-hollow", "Fern Hollow", "Shaded woodland canopy and bioluminescent dew", NATURE, true, 148f, 0.82f, 88f, 0.76f, 152f, 0.28f, FLUID_BOKEH, SPARKLES, LEAF_PIN, -10f, 1.1f, 1.1f, 0.9f, 16, true, 3),
        ThemeBlueprint("olive-terrace", "Olive Terrace", "Mediterranean olive leaf and sunlit stone", NATURE, false, 82f, 0.68f, 34f, 0.74f, 76f, 0.24f, BOTANICAL_DRIFT, COINS, GLASSES, 18f, 0.95f, 1.0f, 0.8f, 14, true, 2),
        ThemeBlueprint("cypress-twilight", "Cypress Twilight", "Evening cypress silhouettes with firefly sparks", NATURE, true, 178f, 0.78f, 48f, 0.88f, 190f, 0.30f, FLUID_BOKEH, EMBERS, SCARF, 22f, 1.25f, 1.15f, 0.95f, 18, true, 4),
        ThemeBlueprint("clover-field", "Clover Field", "Lush four-leaf emerald meadows and sunbeams", NATURE, false, 144f, 0.76f, 52f, 0.82f, 140f, 0.28f, BOTANICAL_DRIFT, SPARKLES, LEAF_PIN, -16f, 1.2f, 1.0f, 1.0f, 16, true, 2),
        ThemeBlueprint("birch-glade", "Birch Glade", "Pale birch bark cream and mossy forest green", NATURE, false, 118f, 0.64f, 38f, 0.72f, 46f, 0.20f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, 8f, 1.0f, 0.9f, 0.85f, 16, true, 3),
        ThemeBlueprint("canyon-sunset", "Canyon Sunset", "Dusk sandstone dark palette with ochre flares", NATURE, true, 18f, 0.84f, 42f, 0.88f, 14f, 0.28f, AURORA_RIBBONS, EMBERS, GLASSES, -20f, 1.0f, 1.2f, 0.85f, 12, true, 4),
        ThemeBlueprint("pine-ridge", "Pine Ridge", "Mountain timberline teal and alpine glacier snow", NATURE, true, 162f, 0.78f, 198f, 0.76f, 174f, 0.28f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, -12f, 1.2f, 1.0f, 0.9f, 18, true, 3),
        ThemeBlueprint("lavender-valley", "Lavender Valley", "Provence herb fields and warm limestone", NATURE, false, 266f, 0.66f, 142f, 0.64f, 268f, 0.24f, BOTANICAL_DRIFT, SAKURA, LEAF_PIN, 12f, 1.05f, 1.15f, 0.85f, 16, true, 2),

        // ==========================================
        // 3. SPACE (14 new themes)
        // ==========================================
        ThemeBlueprint("andromeda-drift", "Andromeda Drift", "Deep galactic core with magenta and cyan dust", SPACE, true, 286f, 0.84f, 192f, 0.86f, 258f, 0.34f, STARFIELD_PARALLAX, STARS, STAR_PIN, 15f, 1.3f, 1.1f, 1.1f, 20, false, 1),
        ThemeBlueprint("lunar-regolith", "Lunar Regolith", "Bright moonstone daylight and crater slate", SPACE, false, 224f, 0.56f, 264f, 0.62f, 224f, 0.16f, CELESTIAL_ORBITS, STARS, GLASSES, 0f, 0.9f, 1.0f, 0.8f, 12, false, 1),
        ThemeBlueprint("nebula-rose", "Nebula Rose", "Hydrogen-alpha rose clouds and pulsar blue", SPACE, true, 332f, 0.86f, 198f, 0.84f, 304f, 0.30f, AURORA_RIBBONS, SPARKLES, STAR_PIN, 25f, 1.1f, 1.2f, 0.9f, 16, true, 3),
        ThemeBlueprint("saturn-rings", "Saturn Rings", "Gilded planetary gold rings against deep void", SPACE, true, 42f, 0.86f, 212f, 0.78f, 232f, 0.24f, CELESTIAL_ORBITS, STARS, STAR_PIN, -22f, 1.0f, 1.15f, 0.95f, 15, true, 2),
        ThemeBlueprint("supernova-crest", "Supernova Crest", "Blazing stellar white-gold and cobalt shockwave", SPACE, false, 28f, 0.84f, 222f, 0.82f, 38f, 0.26f, VOLUMETRIC_RAYS, SPARKLES, STAR_PIN, 0f, 1.4f, 1.2f, 1.05f, 16, true, 4),
        ThemeBlueprint("event-horizon", "Event Horizon", "Gravity-warped obsidian black hole with amber disk", SPACE, true, 26f, 0.92f, 274f, 0.82f, 252f, 0.20f, CELESTIAL_ORBITS, EMBERS, HEADSET, 12f, 1.5f, 1.2f, 1.15f, 18, true, 5),
        ThemeBlueprint("orion-belt", "Orion Belt", "Crisp winter constellation blue on ink black", SPACE, true, 208f, 0.88f, 44f, 0.86f, 222f, 0.30f, STARFIELD_PARALLAX, STARS, STAR_PIN, -8f, 1.2f, 1.0f, 1.0f, 20, true, 2),
        ThemeBlueprint("pulsar-mint", "Pulsar Mint", "Spinning neutron star teal sweeps in deep space", SPACE, true, 172f, 0.88f, 282f, 0.80f, 202f, 0.28f, CELESTIAL_ORBITS, STARS, HEADSET, 32f, 1.35f, 1.1f, 1.2f, 16, true, 4),
        ThemeBlueprint("martian-orbit", "Martian Orbit", "Iron-oxide crimson surface and dusty apricot glow", SPACE, true, 12f, 0.84f, 38f, 0.80f, 10f, 0.26f, STARFIELD_PARALLAX, EMBERS, GLASSES, 18f, 1.1f, 1.0f, 0.95f, 18, true, 3),
        ThemeBlueprint("comet-trail", "Comet Trail", "Icy cerulean dust tail sweeping morning twilight", SPACE, false, 198f, 0.80f, 256f, 0.72f, 202f, 0.28f, STARFIELD_PARALLAX, SPARKLES, STAR_PIN, -30f, 1.3f, 1.1f, 1.1f, 18, true, 3),
        ThemeBlueprint("eclipse-corona", "Eclipse Corona", "Solar corona silver-gold halo on pure night", SPACE, true, 46f, 0.88f, 246f, 0.78f, 240f, 0.16f, MINIMAL_RIPPLES, STARS, GLASSES, 0f, 1.0f, 1.2f, 0.85f, 14, true, 5),
        ThemeBlueprint("titan-methane", "Titan Methane", "Amber atmospheric haze over dark hydrocarbon seas", SPACE, true, 34f, 0.82f, 188f, 0.74f, 32f, 0.22f, AURORA_RIBBONS, EMBERS, SCARF, 14f, 0.95f, 1.15f, 0.8f, 14, true, 4),
        ThemeBlueprint("celestial-ivory", "Celestial Ivory", "Observatory star-chart cream with brass & indigo", SPACE, false, 238f, 0.74f, 40f, 0.82f, 44f, 0.22f, CELESTIAL_ORBITS, STARS, GLASSES, 10f, 1.0f, 1.0f, 0.85f, 14, true, 2),
        ThemeBlueprint("quasar-violet", "Quasar Violet", "High-energy ultraviolet beams across deep cosmos", SPACE, true, 272f, 0.90f, 186f, 0.88f, 266f, 0.34f, VOLUMETRIC_RAYS, STARS, STAR_PIN, 42f, 1.4f, 1.1f, 1.15f, 18, true, 6),

        // ==========================================
        // 4. FANTASY (14 new themes)
        // ==========================================
        ThemeBlueprint("enchanted-glade", "Enchanted Glade", "Fey emerald canopy with floating pixie gold", FANTASY, true, 152f, 0.84f, 48f, 0.90f, 162f, 0.32f, FLUID_BOKEH, SPARKLES, LEAF_PIN, 10f, 1.1f, 1.2f, 0.9f, 18, false, 1),
        ThemeBlueprint("dragon-ember", "Dragon Ember", "Obsidian fortress scales and molten ruby flame", FANTASY, true, 6f, 0.88f, 38f, 0.90f, 8f, 0.28f, VOLUMETRIC_RAYS, EMBERS, STAR_PIN, -25f, 1.3f, 1.1f, 1.1f, 18, true, 3),
        ThemeBlueprint("fae-blossom", "Fae Blossom", "Iridescent lilac and rose magic on pearl silk", FANTASY, false, 308f, 0.74f, 188f, 0.72f, 306f, 0.28f, BOTANICAL_DRIFT, SAKURA, STAR_PIN, 16f, 1.1f, 1.15f, 0.9f, 16, false, 1),
        ThemeBlueprint("arcane-grimoire", "Arcane Grimoire", "Royal sapphire sigils and golden runes on dark", FANTASY, true, 232f, 0.86f, 44f, 0.88f, 238f, 0.30f, GEOMETRIC_TESSELLATION, SPARKLES, GLASSES, 0f, 1.2f, 1.0f, 0.9f, 14, true, 3),
        ThemeBlueprint("moonwell-spring", "Moonwell Spring", "Luminous silver-teal fountain of the ancients", FANTASY, true, 182f, 0.82f, 264f, 0.78f, 198f, 0.32f, MINIMAL_RIPPLES, BUBBLES, STAR_PIN, 0f, 1.05f, 1.1f, 0.85f, 14, true, 4),
        ThemeBlueprint("griffin-banner", "Griffin Banner", "Heraldic scarlet and gold leaf on warm vellum", FANTASY, false, 354f, 0.78f, 40f, 0.84f, 42f, 0.26f, LUXURY_PRISM, COINS, STAR_PIN, 20f, 1.1f, 1.0f, 0.9f, 14, true, 2),
        ThemeBlueprint("crystal-cavern", "Crystal Cavern", "Amethyst geodes refracting cyan underground light", FANTASY, true, 276f, 0.86f, 184f, 0.86f, 268f, 0.30f, LUXURY_PRISM, SPARKLES, GLASSES, -18f, 1.25f, 1.1f, 0.95f, 16, true, 4),
        ThemeBlueprint("elven-citadel", "Elven Citadel", "Sunlit marble towers and laurel emerald trim", FANTASY, false, 160f, 0.70f, 42f, 0.80f, 48f, 0.22f, CELESTIAL_ORBITS, SPARKLES, LEAF_PIN, 8f, 0.95f, 1.0f, 0.8f, 12, true, 3),
        ThemeBlueprint("phoenix-crest", "Phoenix Crest", "Resurgent saffron plumage and violet sparks", FANTASY, true, 28f, 0.90f, 286f, 0.82f, 18f, 0.28f, AURORA_RIBBONS, EMBERS, STAR_PIN, 30f, 1.3f, 1.2f, 1.1f, 16, true, 5),
        ThemeBlueprint("unicorn-mist", "Unicorn Mist", "Pastel rainbow shimmer over luminous cloud white", FANTASY, false, 294f, 0.70f, 184f, 0.74f, 270f, 0.24f, WATERCOLOR_WASH, SPARKLES, STAR_PIN, -12f, 1.0f, 1.15f, 0.85f, 14, true, 2),
        ThemeBlueprint("shadow-cloak", "Shadow Cloak", "Twilight assassin indigo with moon-steel highlights", FANTASY, true, 212f, 0.78f, 344f, 0.78f, 224f, 0.24f, PRECIPITATION_RAIN_SNOW, STARS, SCARF, 18f, 1.2f, 1.0f, 1.05f, 18, true, 5),
        ThemeBlueprint("alchemy-gold", "Alchemy Gold", "Philosopher's amber elixir and arcane emerald", FANTASY, false, 38f, 0.86f, 162f, 0.76f, 44f, 0.30f, COINS_TUMBLE, COINS, GLASSES, -8f, 1.15f, 1.05f, 0.95f, 16, true, 4),
        ThemeBlueprint("starlight-sanctum", "Starlight Sanctum", "Astral cathedral violet with golden halos", FANTASY, true, 256f, 0.84f, 48f, 0.88f, 248f, 0.32f, STARFIELD_PARALLAX, STARS, STAR_PIN, 0f, 1.1f, 1.1f, 0.9f, 18, true, 6),
        ThemeBlueprint("merfolk-grotto", "Merfolk Grotto", "Bioluminescent turquoise cave and coral light", FANTASY, true, 174f, 0.88f, 336f, 0.80f, 188f, 0.34f, OCEAN_CAUSTICS, BUBBLES, STAR_PIN, 14f, 1.2f, 1.15f, 0.95f, 16, true, 3),

        // ==========================================
        // 5. MINIMAL (14 new themes)
        // ==========================================
        ThemeBlueprint("nordic-chalk", "Nordic Chalk", "Matte Scandinavian white with calm slate ink", MINIMAL, false, 210f, 0.42f, 172f, 0.46f, 210f, 0.08f, MINIMAL_RIPPLES, SNOW, NONE, 0f, 0.75f, 0.85f, 0.65f, 8, false, 1),
        ThemeBlueprint("zen-ink", "Zen Ink", "Warm sumi-e charcoal dark mode with bone accents", MINIMAL, true, 200f, 0.35f, 42f, 0.55f, 210f, 0.10f, MINIMAL_RIPPLES, STARS, NONE, 0f, 0.7f, 0.9f, 0.6f, 8, false, 1),
        ThemeBlueprint("architect-grid", "Architect Grid", "Drafting paper white with blueprint cobalt lines", MINIMAL, false, 216f, 0.76f, 24f, 0.68f, 214f, 0.10f, GEOMETRIC_TESSELLATION, SPARKLES, GLASSES, 0f, 0.9f, 0.8f, 0.7f, 10, false, 1),
        ThemeBlueprint("monolith-dark", "Monolith Dark", "Clean slate obsidian with crisp silver geometry", MINIMAL, true, 218f, 0.48f, 184f, 0.52f, 218f, 0.12f, GEOMETRIC_TESSELLATION, STARS, GLASSES, 45f, 0.85f, 0.8f, 0.7f, 10, true, 2),
        ThemeBlueprint("warm-paper", "Warm Paper", "Bookbinders cream canvas with sepia ink", MINIMAL, false, 30f, 0.56f, 168f, 0.50f, 40f, 0.18f, WATERCOLOR_WASH, SPARKLES, GLASSES, 0f, 0.75f, 0.85f, 0.65f, 8, false, 1),
        ThemeBlueprint("quiet-pebble", "Quiet Pebble", "Smooth river stone gray daylight with moss hint", MINIMAL, false, 152f, 0.46f, 210f, 0.48f, 150f, 0.12f, MINIMAL_RIPPLES, BUBBLES, NONE, 0f, 0.8f, 0.85f, 0.7f, 9, true, 2),
        ThemeBlueprint("carbon-studio", "Carbon Studio", "Matte carbon fiber dark canvas with amber cursor", MINIMAL, true, 38f, 0.78f, 204f, 0.64f, 220f, 0.10f, CYBER_CIRCUIT, SPARKLES, NONE, 0f, 0.9f, 0.75f, 0.75f, 10, true, 2),
        ThemeBlueprint("swiss-vermilion", "Swiss Vermilion", "Typography-first alabaster with vermilion red", MINIMAL, false, 6f, 0.82f, 220f, 0.65f, 0f, 0.08f, GEOMETRIC_TESSELLATION, COINS, GLASSES, 0f, 0.95f, 0.8f, 0.75f, 10, true, 3),
        ThemeBlueprint("pure-fog", "Pure Fog", "Overcast morning mist with soft teal punctuation", MINIMAL, false, 186f, 0.54f, 232f, 0.50f, 195f, 0.12f, FLUID_BOKEH, BUBBLES, SCARF, 0f, 0.7f, 0.85f, 0.65f, 9, true, 2),
        ThemeBlueprint("slate-mono", "Slate Mono", "Deep charcoal slate with crisp steel cyan", MINIMAL, true, 196f, 0.56f, 240f, 0.48f, 214f, 0.14f, VOLUMETRIC_RAYS, STARS, NONE, 18f, 0.8f, 0.8f, 0.7f, 9, true, 2),
        ThemeBlueprint("sandstone-calm", "Sandstone Calm", "Minimal desert sand with understated terracotta", MINIMAL, false, 20f, 0.58f, 194f, 0.52f, 36f, 0.20f, MINIMAL_RIPPLES, EMBERS, NONE, 0f, 0.8f, 0.85f, 0.65f, 8, true, 3),
        ThemeBlueprint("midnight-quiet", "Midnight Quiet", "Ultra-calm blue-black canvas with lavender dots", MINIMAL, true, 252f, 0.56f, 188f, 0.52f, 236f, 0.18f, FLUID_BOKEH, STARS, NONE, 0f, 0.75f, 0.85f, 0.6f, 9, true, 3),
        ThemeBlueprint("oat-milk", "Oat Milk", "Warm oat daylight paired with espresso brown ink", MINIMAL, false, 28f, 0.52f, 146f, 0.48f, 38f, 0.22f, COINS_TUMBLE, COINS, SCARF, 0f, 0.8f, 0.8f, 0.7f, 10, true, 2),
        ThemeBlueprint("basalt-clean", "Basalt Clean", "Volcanic dark gray with crisp sea-glass green", MINIMAL, true, 166f, 0.62f, 44f, 0.68f, 200f, 0.12f, MINIMAL_RIPPLES, BUBBLES, GLASSES, 0f, 0.85f, 0.85f, 0.7f, 10, true, 3),

        // ==========================================
        // 6. ABSTRACT (14 new themes)
        // ==========================================
        ThemeBlueprint("kaleidoscope-bloom", "Kaleidoscope Bloom", "Shifting jewel facets over clean alabaster", ABSTRACT, false, 312f, 0.78f, 186f, 0.76f, 300f, 0.18f, GEOMETRIC_TESSELLATION, SPARKLES, GLASSES, 15f, 1.3f, 1.15f, 1.0f, 16, false, 1),
        ThemeBlueprint("kinetic-obsidian", "Kinetic Obsidian", "Dynamic angular ribbons in coral and electric blue", ABSTRACT, true, 10f, 0.88f, 202f, 0.86f, 224f, 0.20f, AURORA_RIBBONS, SPARKLES, HEADSET, 35f, 1.4f, 1.2f, 1.1f, 16, true, 2),
        ThemeBlueprint("bauhaus-primary", "Bauhaus Primary", "Modernist cobalt, ochre, and cream geometry", ABSTRACT, false, 222f, 0.82f, 38f, 0.86f, 46f, 0.20f, GEOMETRIC_TESSELLATION, COINS, GLASSES, 0f, 1.1f, 1.0f, 0.9f, 14, false, 1),
        ThemeBlueprint("chroma-flux", "Chroma Flux", "Intertwined plasma ribbons across deep indigo", ABSTRACT, true, 290f, 0.86f, 164f, 0.84f, 256f, 0.28f, AURORA_RIBBONS, STARS, STAR_PIN, -24f, 1.35f, 1.25f, 1.05f, 16, true, 3),
        ThemeBlueprint("voronoi-glass", "Voronoi Glass", "Translucent cyan and amber shards over white", ABSTRACT, false, 192f, 0.76f, 32f, 0.82f, 196f, 0.20f, LUXURY_PRISM, SPARKLES, GLASSES, 28f, 1.2f, 1.1f, 0.95f, 15, true, 3),
        ThemeBlueprint("wave-interference", "Wave Interference", "Harmonic concentric ripples in emerald and gold", ABSTRACT, true, 162f, 0.84f, 46f, 0.86f, 184f, 0.24f, MINIMAL_RIPPLES, BUBBLES, NONE, 0f, 1.4f, 1.2f, 1.0f, 16, true, 2),
        ThemeBlueprint("pendulum-arc", "Pendulum Arc", "Rhythmic orbital arcs in plum and tangerine", ABSTRACT, false, 282f, 0.74f, 24f, 0.82f, 36f, 0.22f, CELESTIAL_ORBITS, COINS, STAR_PIN, 18f, 1.15f, 1.1f, 0.95f, 14, true, 4),
        ThemeBlueprint("prism-fracture", "Prism Fracture", "Dark gallery charcoal split by spectrum rays", ABSTRACT, true, 328f, 0.86f, 178f, 0.84f, 240f, 0.16f, VOLUMETRIC_RAYS, SPARKLES, GLASSES, -38f, 1.3f, 1.15f, 1.0f, 16, true, 4),
        ThemeBlueprint("lissajous-silk", "Lissajous Silk", "Fluid rose-gold curves over luminous ivory", ABSTRACT, false, 344f, 0.74f, 40f, 0.80f, 350f, 0.20f, AURORA_RIBBONS, SAKURA, SCARF, 12f, 1.2f, 1.1f, 0.85f, 14, true, 3),
        ThemeBlueprint("isometric-pulse", "Isometric Pulse", "Stepped isometric diamonds in teal and coral", ABSTRACT, true, 178f, 0.84f, 12f, 0.84f, 206f, 0.22f, GEOMETRIC_TESSELLATION, COINS, HEADSET, 30f, 1.25f, 1.05f, 1.0f, 16, true, 4),
        ThemeBlueprint("bokeh-dream", "Bokeh Dream", "Overlapping luminous spheres on twilight violet", ABSTRACT, true, 268f, 0.82f, 332f, 0.82f, 258f, 0.26f, FLUID_BOKEH, SPARKLES, STAR_PIN, 0f, 1.0f, 1.25f, 0.85f, 18, true, 2),
        ThemeBlueprint("ribbon-twist", "Ribbon Twist", "Sculpted mint and cobalt waves on crisp paper", ABSTRACT, false, 164f, 0.76f, 224f, 0.78f, 176f, 0.20f, AURORA_RIBBONS, BUBBLES, GLASSES, -14f, 1.15f, 1.1f, 0.9f, 14, true, 3),
        ThemeBlueprint("moire-shadow", "Moire Shadow", "Hypnotic dark-mode interference rings and amber", ABSTRACT, true, 44f, 0.86f, 210f, 0.80f, 220f, 0.18f, MINIMAL_RIPPLES, STARS, GLASSES, 0f, 1.5f, 1.1f, 0.95f, 18, true, 5),
        ThemeBlueprint("pastel-mosaic", "Pastel Mosaic", "Tactile peach and sky tiles in soft daylight", ABSTRACT, false, 22f, 0.74f, 198f, 0.72f, 32f, 0.24f, GEOMETRIC_TESSELLATION, COINS, LEAF_PIN, 22f, 1.05f, 1.0f, 0.85f, 15, true, 2),

        // ==========================================
        // 7. SEASONAL (14 new themes)
        // ==========================================
        ThemeBlueprint("spring-tulip", "Spring Tulip", "Fresh April meadow green and coral tulip buds", SEASONAL, false, 352f, 0.76f, 136f, 0.70f, 110f, 0.24f, BOTANICAL_DRIFT, SAKURA, LEAF_PIN, 14f, 1.1f, 1.1f, 0.9f, 16, false, 1),
        ThemeBlueprint("summer-solstice", "Summer Solstice", "Golden June sunlight and bright azure skies", SEASONAL, false, 42f, 0.86f, 198f, 0.80f, 46f, 0.34f, VOLUMETRIC_RAYS, SPARKLES, GLASSES, 32f, 1.2f, 1.1f, 0.95f, 16, false, 1),
        ThemeBlueprint("monsoon-sky", "Monsoon Sky", "Stormy teal twilight with gentle diagonal rainfall", SEASONAL, true, 192f, 0.82f, 156f, 0.74f, 206f, 0.28f, PRECIPITATION_RAIN_SNOW, BUBBLES, SCARF, 14f, 1.4f, 1.0f, 1.25f, 22, true, 2),
        ThemeBlueprint("harvest-moon", "Harvest Moon", "Crisp October night amber and deep plum sky", SEASONAL, true, 32f, 0.88f, 276f, 0.76f, 256f, 0.26f, CELESTIAL_ORBITS, EMBERS, SCARF, -10f, 1.0f, 1.15f, 0.85f, 14, true, 2),
        ThemeBlueprint("frost-pine", "Frost Pine", "Crisp winter daylight with evergreen and ice", SEASONAL, false, 168f, 0.72f, 202f, 0.74f, 194f, 0.24f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, -8f, 1.1f, 0.95f, 0.85f, 18, false, 1),
        ThemeBlueprint("cherry-twilight", "Cherry Twilight", "Evening lantern light under drifting sakura petals", SEASONAL, true, 336f, 0.82f, 42f, 0.84f, 324f, 0.26f, BOTANICAL_DRIFT, SAKURA, STAR_PIN, 18f, 1.15f, 1.2f, 0.9f, 18, true, 3),
        ThemeBlueprint("pumpkin-spice", "Pumpkin Spice", "Warm autumn cinnamon cream and nutmeg accents", SEASONAL, false, 24f, 0.84f, 356f, 0.72f, 34f, 0.30f, BOTANICAL_DRIFT, EMBERS, SCARF, 22f, 1.0f, 1.1f, 0.85f, 16, true, 2),
        ThemeBlueprint("snowfall-chalet", "Snowfall Chalet", "Timberline pine dark mode with calm snowflakes", SEASONAL, true, 198f, 0.78f, 28f, 0.82f, 212f, 0.24f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, 6f, 1.0f, 1.0f, 0.8f, 20, true, 3),
        ThemeBlueprint("sunflower-breeze", "Sunflower Breeze", "Late-summer amber petals and meadow green", SEASONAL, false, 44f, 0.86f, 132f, 0.70f, 50f, 0.32f, FLUID_BOKEH, COINS, LEAF_PIN, 0f, 1.05f, 1.1f, 0.9f, 15, true, 2),
        ThemeBlueprint("equinox-amber", "Equinox Amber", "Balanced twilight charcoal with golden leaf fall", SEASONAL, true, 36f, 0.84f, 168f, 0.74f, 28f, 0.20f, BOTANICAL_DRIFT, EMBERS, SCARF, -20f, 1.1f, 1.15f, 0.85f, 16, true, 4),
        ThemeBlueprint("may-blossom", "May Blossom", "Orchard apple-blossom white with fresh sage", SEASONAL, false, 346f, 0.68f, 128f, 0.66f, 350f, 0.22f, BOTANICAL_DRIFT, SAKURA, LEAF_PIN, 10f, 1.0f, 1.05f, 0.85f, 16, true, 2),
        ThemeBlueprint("winter-solstice", "Winter Solstice", "Longest night indigo with aurora ribbons and snow", SEASONAL, true, 204f, 0.84f, 268f, 0.78f, 224f, 0.30f, AURORA_RIBBONS, SNOW, SCARF, 12f, 1.1f, 1.1f, 0.8f, 16, true, 4),
        ThemeBlueprint("cranberry-frost", "Cranberry Frost", "Festive garnet berry and crisp frost white", SEASONAL, false, 346f, 0.80f, 162f, 0.70f, 348f, 0.20f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, 5f, 1.05f, 0.95f, 0.85f, 18, true, 3),
        ThemeBlueprint("golden-harvest", "Golden Harvest", "Abundant wheat gold and rich twilight cobalt", SEASONAL, true, 44f, 0.88f, 214f, 0.76f, 36f, 0.20f, COINS_TUMBLE, COINS, STAR_PIN, 0f, 1.1f, 1.1f, 0.9f, 16, true, 3),

        // ==========================================
        // 8. NEON (14 new themes)
        // ==========================================
        ThemeBlueprint("laser-cyan", "Laser Cyan", "High-contrast obsidian with razor-bright cyan beams", NEON, true, 186f, 0.94f, 316f, 0.88f, 198f, 0.28f, VOLUMETRIC_RAYS, SPARKLES, HEADSET, 38f, 1.5f, 1.15f, 1.25f, 16, false, 1),
        ThemeBlueprint("hyper-lime", "Hyper Lime", "Acid chartreuse circuit traces on void black", NEON, true, 88f, 0.92f, 188f, 0.88f, 120f, 0.22f, CYBER_CIRCUIT, COINS, HEADSET, 0f, 1.4f, 1.05f, 1.2f, 16, true, 2),
        ThemeBlueprint("plasma-magenta", "Plasma Magenta", "Electric magenta waves over midnight purple", NEON, true, 314f, 0.92f, 184f, 0.90f, 286f, 0.30f, AURORA_RIBBONS, SPARKLES, HEADSET, -18f, 1.45f, 1.2f, 1.2f, 16, true, 3),
        ThemeBlueprint("neon-tangerine", "Neon Tangerine", "Bright daylight-pop citrus coral and cobalt flash", NEON, false, 20f, 0.90f, 212f, 0.86f, 28f, 0.24f, GEOMETRIC_TESSELLATION, EMBERS, GLASSES, 24f, 1.35f, 1.1f, 1.15f, 15, true, 2),
        ThemeBlueprint("vapor-teal", "Vapor Teal", "90s arcade teal and pink horizon grid", NEON, true, 174f, 0.90f, 328f, 0.86f, 258f, 0.30f, CYBER_CIRCUIT, STARS, GLASSES, 0f, 1.3f, 1.1f, 1.1f, 16, true, 3),
        ThemeBlueprint("ultraviolet-buzz", "Ultraviolet Buzz", "Blacklight violet with neon aqua pulses", NEON, true, 268f, 0.92f, 176f, 0.90f, 264f, 0.34f, CYBER_CIRCUIT, SPARKLES, HEADSET, 15f, 1.4f, 1.1f, 1.2f, 18, true, 4),
        ThemeBlueprint("volt-daybreak", "Volt Daybreak", "Clean crisp white electrified by teal & violet", NEON, false, 178f, 0.86f, 276f, 0.84f, 182f, 0.18f, CYBER_CIRCUIT, SPARKLES, HEADSET, 0f, 1.3f, 1.0f, 1.15f, 14, true, 2),
        ThemeBlueprint("arcade-gold", "Arcade Gold", "Coin-op cabinet midnight blue and neon gold", NEON, true, 46f, 0.94f, 190f, 0.90f, 232f, 0.30f, COINS_TUMBLE, COINS, HEADSET, 0f, 1.35f, 1.15f, 1.2f, 18, true, 3),
        ThemeBlueprint("radium-green", "Radium Green", "Glowing phosphor emerald on pitch dark slate", NEON, true, 142f, 0.92f, 196f, 0.86f, 156f, 0.24f, MINIMAL_RIPPLES, SPARKLES, GLASSES, 0f, 1.4f, 1.15f, 1.15f, 16, true, 4),
        ThemeBlueprint("disco-prism", "Disco Prism", "Faceted nightlife pink and cyan spotlights", NEON, true, 326f, 0.90f, 190f, 0.90f, 272f, 0.26f, LUXURY_PRISM, SPARKLES, GLASSES, 22f, 1.5f, 1.2f, 1.2f, 18, true, 5),
        ThemeBlueprint("synth-crimson", "Synth Crimson", "Outrun ruby taillights and cyan horizon grid", NEON, true, 350f, 0.90f, 188f, 0.88f, 248f, 0.28f, GEOMETRIC_TESSELLATION, EMBERS, HEADSET, -12f, 1.4f, 1.1f, 1.15f, 16, true, 4),
        ThemeBlueprint("cyber-peach", "Cyber Peach", "Bright crisp cream with punchy neon coral & teal", NEON, false, 12f, 0.88f, 178f, 0.84f, 20f, 0.20f, FLUID_BOKEH, BUBBLES, HEADSET, 0f, 1.25f, 1.15f, 1.1f, 16, true, 3),
        ThemeBlueprint("holo-emerald", "Holo Emerald", "Holographic neon jade ribbons over dark carbon", NEON, true, 158f, 0.92f, 278f, 0.84f, 180f, 0.24f, AURORA_RIBBONS, SPARKLES, HEADSET, 28f, 1.35f, 1.2f, 1.15f, 16, true, 5),
        ThemeBlueprint("neon-cobalt", "Neon Cobalt", "Electric cobalt blue and vivid canary accents", NEON, true, 214f, 0.94f, 50f, 0.92f, 224f, 0.32f, VOLUMETRIC_RAYS, STARS, HEADSET, -32f, 1.4f, 1.15f, 1.2f, 16, true, 4),

        // ==========================================
        // 9. DARK (14 new themes)
        // ==========================================
        ThemeBlueprint("velvet-obsidian", "Velvet Obsidian", "True pitch charcoal with subtle champagne shimmer", DARK, true, 40f, 0.72f, 212f, 0.62f, 220f, 0.10f, LUXURY_PRISM, SPARKLES, STAR_PIN, 18f, 0.95f, 1.0f, 0.8f, 12, false, 1),
        ThemeBlueprint("charcoal-crimson", "Charcoal Crimson", "Smoky volcanic slate with deep crimson warmth", DARK, true, 352f, 0.82f, 36f, 0.78f, 0f, 0.14f, FLUID_BOKEH, EMBERS, NONE, 0f, 0.9f, 1.1f, 0.8f, 14, false, 1),
        ThemeBlueprint("abyssal-slate", "Abyssal Slate", "Deep ocean-trench blue-black with glacier blue", DARK, true, 204f, 0.78f, 174f, 0.72f, 212f, 0.24f, OCEAN_CAUSTICS, BUBBLES, GLASSES, -12f, 0.95f, 1.1f, 0.8f, 14, true, 2),
        ThemeBlueprint("eclipse-plum", "Eclipse Plum", "Rich aubergine night surfaces with soft rose gold", DARK, true, 294f, 0.74f, 28f, 0.80f, 290f, 0.24f, CELESTIAL_ORBITS, STARS, STAR_PIN, 14f, 1.0f, 1.05f, 0.85f, 14, true, 2),
        ThemeBlueprint("shadow-moss", "Shadow Moss", "Night forest bark with luminous sage accents", DARK, true, 148f, 0.72f, 46f, 0.76f, 152f, 0.20f, BOTANICAL_DRIFT, SPARKLES, LEAF_PIN, 10f, 0.9f, 1.05f, 0.75f, 14, true, 3),
        ThemeBlueprint("iron-forge", "Iron Forge", "Cast-iron dark mode with glowing forge embers", DARK, true, 22f, 0.88f, 44f, 0.86f, 18f, 0.16f, VOLUMETRIC_RAYS, EMBERS, NONE, -26f, 1.15f, 1.1f, 0.95f, 16, true, 3),
        ThemeBlueprint("midnight-teal", "Midnight Teal", "Low-glare teal slate crafted for evening focus", DARK, true, 176f, 0.80f, 206f, 0.74f, 186f, 0.24f, MINIMAL_RIPPLES, BUBBLES, GLASSES, 0f, 0.9f, 1.0f, 0.8f, 12, true, 2),
        ThemeBlueprint("nocturne-violet", "Nocturne Violet", "Velvet midnight violet with crisp lilac stars", DARK, true, 266f, 0.80f, 190f, 0.76f, 260f, 0.26f, STARFIELD_PARALLAX, STARS, STAR_PIN, 8f, 1.0f, 1.05f, 0.85f, 18, true, 3),
        ThemeBlueprint("onyx-cobalt", "Onyx Cobalt", "Satin dark onyx paired with clear sapphire blue", DARK, true, 220f, 0.84f, 160f, 0.76f, 224f, 0.20f, GEOMETRIC_TESSELLATION, STARS, HEADSET, 24f, 1.1f, 0.95f, 0.9f, 14, true, 4),
        ThemeBlueprint("dark-mahogany", "Dark Mahogany", "Rich library wood tones with warm brass glow", DARK, true, 18f, 0.74f, 42f, 0.82f, 16f, 0.24f, FLUID_BOKEH, COINS, GLASSES, 0f, 0.85f, 1.05f, 0.75f, 12, true, 4),
        ThemeBlueprint("obsidian-rose", "Obsidian Rose", "Deep jet surfaces softened by dusky rose quartz", DARK, true, 338f, 0.76f, 210f, 0.68f, 334f, 0.18f, WATERCOLOR_WASH, SAKURA, STAR_PIN, -16f, 0.9f, 1.1f, 0.8f, 12, true, 3),
        ThemeBlueprint("graphite-mint", "Graphite Mint", "Precision dark gray with calm seafoam mint", DARK, true, 162f, 0.78f, 204f, 0.72f, 190f, 0.14f, CYBER_CIRCUIT, SPARKLES, HEADSET, 0f, 1.05f, 0.9f, 0.9f, 14, true, 2),
        ThemeBlueprint("ink-cocoa", "Ink Cocoa", "Warm dark espresso ink with soft honeyed gold", DARK, true, 34f, 0.80f, 174f, 0.68f, 28f, 0.20f, PRECIPITATION_RAIN_SNOW, EMBERS, SCARF, 6f, 0.95f, 1.0f, 0.8f, 16, true, 4),
        ThemeBlueprint("night-orchid", "Night Orchid", "Exotic dark indigo with bright orchid petals", DARK, true, 298f, 0.82f, 46f, 0.82f, 280f, 0.26f, BOTANICAL_DRIFT, SAKURA, STAR_PIN, 14f, 1.0f, 1.1f, 0.85f, 15, true, 5),

        // ==========================================
        // 10. LIGHT (14 new themes)
        // ==========================================
        ThemeBlueprint("morning-cloud", "Morning Cloud", "Airy cloud-white canvas with sky blue highlights", LIGHT, false, 204f, 0.78f, 166f, 0.68f, 206f, 0.24f, WATERCOLOR_WASH, BUBBLES, NONE, 0f, 0.85f, 1.0f, 0.8f, 12, false, 1),
        ThemeBlueprint("porcelain-rose", "Porcelain Rose", "Translucent porcelain daylight and dusty rose", LIGHT, false, 342f, 0.72f, 26f, 0.74f, 348f, 0.24f, BOTANICAL_DRIFT, SAKURA, STAR_PIN, 12f, 0.95f, 1.0f, 0.85f, 14, false, 1),
        ThemeBlueprint("linen-mint", "Linen Mint", "Breezy cotton white with refreshing spearmint", LIGHT, false, 162f, 0.74f, 198f, 0.70f, 160f, 0.22f, MINIMAL_RIPPLES, BUBBLES, LEAF_PIN, 0f, 0.95f, 0.95f, 0.85f, 12, false, 1),
        ThemeBlueprint("sunbeam-cream", "Sunbeam Cream", "Warm sunlit butter paper with honey bronze ink", LIGHT, false, 38f, 0.82f, 188f, 0.70f, 46f, 0.28f, VOLUMETRIC_RAYS, COINS, GLASSES, 26f, 1.0f, 1.0f, 0.85f, 14, true, 2),
        ThemeBlueprint("glacier-white", "Glacier White", "Crisp glacial white with arctic azure accents", LIGHT, false, 196f, 0.80f, 232f, 0.72f, 198f, 0.22f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, -6f, 1.0f, 0.95f, 0.85f, 18, true, 2),
        ThemeBlueprint("peach-milk", "Peach Milk", "Soft apricot daylight with warm plum ink", LIGHT, false, 18f, 0.76f, 286f, 0.66f, 26f, 0.28f, FLUID_BOKEH, SPARKLES, STAR_PIN, 0f, 0.9f, 1.05f, 0.8f, 14, true, 2),
        ThemeBlueprint("lilac-breeze", "Lilac Breeze", "Delicate lilac morning light with teal accents", LIGHT, false, 274f, 0.70f, 174f, 0.68f, 276f, 0.24f, AURORA_RIBBONS, SAKURA, STAR_PIN, 14f, 0.95f, 1.05f, 0.85f, 12, true, 3),
        ThemeBlueprint("matcha-foam", "Matcha Foam", "Soft steamed matcha cream and bamboo leaf ink", LIGHT, false, 108f, 0.68f, 36f, 0.74f, 104f, 0.24f, WATERCOLOR_WASH, SPARKLES, LEAF_PIN, -10f, 0.9f, 1.0f, 0.75f, 12, true, 2),
        ThemeBlueprint("ivory-indigo", "Ivory Indigo", "Classic fountain-pen indigo on crisp ivory sheets", LIGHT, false, 234f, 0.78f, 38f, 0.80f, 44f, 0.18f, GEOMETRIC_TESSELLATION, STARS, GLASSES, 0f, 1.0f, 0.9f, 0.85f, 12, true, 3),
        ThemeBlueprint("sea-salt", "Sea Salt", "Bright coastal salt flats with deep lagoon teal", LIGHT, false, 178f, 0.74f, 214f, 0.70f, 184f, 0.20f, OCEAN_CAUSTICS, BUBBLES, NONE, 8f, 1.0f, 1.0f, 0.85f, 14, true, 2),
        ThemeBlueprint("apricot-parchment", "Apricot Parchment", "Warm parchment cream with spiced coral highlights", LIGHT, false, 12f, 0.76f, 44f, 0.80f, 36f, 0.26f, COINS_TUMBLE, COINS, GLASSES, 10f, 1.05f, 1.0f, 0.9f, 14, true, 3),
        ThemeBlueprint("skyline-day", "Skyline Day", "Clean daylight blue-gray with vibrant ultramarine", LIGHT, false, 216f, 0.80f, 160f, 0.72f, 214f, 0.20f, VOLUMETRIC_RAYS, SPARKLES, GLASSES, 36f, 1.1f, 0.95f, 0.9f, 12, true, 3),
        ThemeBlueprint("camellia-silk", "Camellia Silk", "Luminous pale silk with crimson camellia accents", LIGHT, false, 348f, 0.78f, 154f, 0.68f, 352f, 0.20f, BOTANICAL_DRIFT, SAKURA, STAR_PIN, -14f, 1.0f, 1.05f, 0.85f, 15, true, 4),
        ThemeBlueprint("champagne-paper", "Champagne Paper", "Effervescent pale champagne with slate & gold", LIGHT, false, 40f, 0.76f, 224f, 0.70f, 46f, 0.24f, LUXURY_PRISM, COINS, GLASSES, 20f, 1.05f, 1.0f, 0.85f, 14, true, 4),

        // ==========================================
        // 11. LUXURY (14 new themes)
        // ==========================================
        ThemeBlueprint("royal-champagne", "Royal Champagne", "Satin ivory silk framed in brushed gold leaf", LUXURY, false, 40f, 0.82f, 286f, 0.70f, 44f, 0.24f, LUXURY_PRISM, COINS, STAR_PIN, 22f, 1.1f, 1.05f, 0.85f, 14, true, 2),
        ThemeBlueprint("obsidian-gold", "Obsidian Gold", "Black marble surfaces and 24k gold refraction", LUXURY, true, 44f, 0.90f, 34f, 0.82f, 36f, 0.14f, LUXURY_PRISM, COINS, STAR_PIN, -20f, 1.15f, 1.1f, 0.9f, 14, true, 2),
        ThemeBlueprint("emerald-estate", "Emerald Estate", "British racing emerald with burnished brass trim", LUXURY, true, 154f, 0.80f, 42f, 0.86f, 156f, 0.26f, LUXURY_PRISM, SPARKLES, GLASSES, 15f, 1.0f, 1.05f, 0.85f, 14, true, 3),
        ThemeBlueprint("rose-gold-atelier", "Rose Gold Atelier", "Warm rose-gold highlights over clean pearl cream", LUXURY, false, 346f, 0.72f, 32f, 0.78f, 352f, 0.22f, FLUID_BOKEH, SPARKLES, STAR_PIN, 0f, 0.95f, 1.1f, 0.8f, 14, true, 3),
        ThemeBlueprint("monaco-sapphire", "Monaco Sapphire", "Riviera sapphire night with crisp platinum lines", LUXURY, true, 222f, 0.84f, 44f, 0.84f, 226f, 0.28f, CELESTIAL_ORBITS, COINS, GLASSES, 18f, 1.05f, 1.05f, 0.85f, 14, true, 4),
        ThemeBlueprint("cashmere-taupe", "Cashmere Taupe", "Soft warm cashmere stone with deep espresso bronze", LUXURY, false, 28f, 0.68f, 210f, 0.62f, 36f, 0.22f, WATERCOLOR_WASH, COINS, SCARF, -8f, 0.85f, 1.0f, 0.75f, 12, true, 3),
        ThemeBlueprint("bordeaux-velvet", "Bordeaux Velvet", "Vintage bordeaux cellar dark mode with amber", LUXURY, true, 344f, 0.78f, 42f, 0.84f, 342f, 0.28f, FLUID_BOKEH, EMBERS, SCARF, 10f, 0.95f, 1.1f, 0.8f, 14, true, 4),
        ThemeBlueprint("pearl-atelier", "Pearl Atelier", "Mother-of-pearl white and soft sapphire sheen", LUXURY, false, 212f, 0.72f, 40f, 0.78f, 46f, 0.16f, LUXURY_PRISM, SPARKLES, STAR_PIN, 28f, 1.05f, 1.0f, 0.85f, 14, true, 3),
        ThemeBlueprint("platinum-vault", "Platinum Vault", "Brushed titanium dark surfaces with ice blue", LUXURY, true, 202f, 0.70f, 46f, 0.80f, 214f, 0.14f, GEOMETRIC_TESSELLATION, COINS, GLASSES, 0f, 1.1f, 0.95f, 0.85f, 14, true, 5),
        ThemeBlueprint("saffron-silk", "Saffron Silk", "Luminous saffron gold and deep imperial plum", LUXURY, false, 34f, 0.84f, 288f, 0.72f, 42f, 0.26f, AURORA_RIBBONS, COINS, STAR_PIN, 14f, 1.05f, 1.05f, 0.85f, 12, true, 4),
        ThemeBlueprint("diamond-nocturne", "Diamond Nocturne", "Starlit obsidian with faceted crystal ice flashes", LUXURY, true, 194f, 0.82f, 260f, 0.76f, 224f, 0.20f, LUXURY_PRISM, STARS, STAR_PIN, -26f, 1.25f, 1.1f, 0.95f, 16, true, 6),
        ThemeBlueprint("ivory-lacquer", "Ivory Lacquer", "Piano lacquer cream with bold cardinal & gold", LUXURY, false, 354f, 0.78f, 40f, 0.82f, 42f, 0.20f, MINIMAL_RIPPLES, COINS, GLASSES, 0f, 0.95f, 1.0f, 0.8f, 12, true, 5),
        ThemeBlueprint("gilded-amethyst", "Gilded Amethyst", "Royal amethyst velvet dark mode with gold leaf", LUXURY, true, 276f, 0.80f, 44f, 0.86f, 274f, 0.28f, LUXURY_PRISM, SPARKLES, STAR_PIN, 20f, 1.1f, 1.1f, 0.85f, 14, true, 5),
        ThemeBlueprint("marble-terrace", "Marble Terrace", "Carrara marble white veined with bronze and jade", LUXURY, false, 164f, 0.68f, 36f, 0.78f, 40f, 0.14f, WATERCOLOR_WASH, SPARKLES, GLASSES, 12f, 0.9f, 1.0f, 0.75f, 12, true, 4),

        // ==========================================
        // 12. TECHNOLOGY (14 new themes)
        // ==========================================
        ThemeBlueprint("matrix-terminal", "Matrix Terminal", "Monochrome phosphor emerald on deep terminal black", TECHNOLOGY, true, 140f, 0.90f, 174f, 0.80f, 146f, 0.20f, CYBER_CIRCUIT, SPARKLES, HEADSET, 0f, 1.4f, 1.0f, 1.2f, 18, false, 1),
        ThemeBlueprint("silicon-wafer", "Silicon Wafer", "Iridescent wafer teal and copper traces on dark", TECHNOLOGY, true, 188f, 0.86f, 28f, 0.86f, 206f, 0.22f, CYBER_CIRCUIT, COINS, GLASSES, 0f, 1.3f, 1.0f, 1.1f, 16, true, 2),
        ThemeBlueprint("quantum-lattice", "Quantum Lattice", "Clean lab white with quantum cobalt and violet", TECHNOLOGY, false, 224f, 0.82f, 272f, 0.78f, 220f, 0.16f, GEOMETRIC_TESSELLATION, STARS, GLASSES, 15f, 1.25f, 1.0f, 1.0f, 16, false, 1),
        ThemeBlueprint("cobalt-telemetry", "Cobalt Telemetry", "Aerospace dark cockpit with HUD cyan instrumentation", TECHNOLOGY, true, 202f, 0.90f, 42f, 0.86f, 214f, 0.28f, CYBER_CIRCUIT, STARS, HEADSET, 0f, 1.35f, 1.05f, 1.15f, 18, true, 3),
        ThemeBlueprint("titanium-os", "Titanium OS", "Industrial aluminum light surfaces and electric blue", TECHNOLOGY, false, 212f, 0.78f, 178f, 0.74f, 214f, 0.12f, CYBER_CIRCUIT, SPARKLES, GLASSES, 0f, 1.1f, 0.9f, 0.95f, 14, true, 2),
        ThemeBlueprint("fiber-optic", "Fiber Optic", "Dark data-center canvas lit by violet-cyan beams", TECHNOLOGY, true, 264f, 0.88f, 184f, 0.88f, 246f, 0.26f, VOLUMETRIC_RAYS, SPARKLES, HEADSET, 32f, 1.45f, 1.15f, 1.2f, 16, true, 3),
        ThemeBlueprint("holo-blueprint", "Holo Blueprint", "Precision CAD cyan schematics over deep blueprint navy", TECHNOLOGY, true, 194f, 0.90f, 154f, 0.82f, 212f, 0.36f, GEOMETRIC_TESSELLATION, STARS, GLASSES, 0f, 1.3f, 1.0f, 1.05f, 16, true, 4),
        ThemeBlueprint("cleanroom-white", "Cleanroom White", "Clinical sterile daylight with high-clarity teal", TECHNOLOGY, false, 182f, 0.78f, 220f, 0.74f, 186f, 0.12f, MINIMAL_RIPPLES, BUBBLES, GLASSES, 0f, 1.1f, 0.95f, 0.9f, 12, true, 2),
        ThemeBlueprint("neural-pulse", "Neural Pulse", "Synaptic amber & violet nodes across dark indigo", TECHNOLOGY, true, 38f, 0.90f, 268f, 0.84f, 242f, 0.24f, CELESTIAL_ORBITS, SPARKLES, HEADSET, 20f, 1.35f, 1.15f, 1.1f, 16, true, 5),
        ThemeBlueprint("crimson-mainframe", "Crimson Mainframe", "Server rack obsidian with crisp telemetry crimson", TECHNOLOGY, true, 354f, 0.88f, 194f, 0.84f, 228f, 0.16f, CYBER_CIRCUIT, EMBERS, HEADSET, 0f, 1.4f, 1.0f, 1.15f, 16, true, 4),
        ThemeBlueprint("amber-oscilloscope", "Amber Oscilloscope", "Retro CRT amber phosphor wave traces on charcoal", TECHNOLOGY, true, 36f, 0.92f, 154f, 0.78f, 30f, 0.14f, AURORA_RIBBONS, SPARKLES, HEADSET, 0f, 1.5f, 1.1f, 1.1f, 14, true, 4),
        ThemeBlueprint("solar-grid", "Solar Grid", "Clean microgrid daylight with emerald & gold nodes", TECHNOLOGY, false, 156f, 0.78f, 40f, 0.84f, 160f, 0.16f, CYBER_CIRCUIT, COINS, GLASSES, 0f, 1.2f, 1.0f, 1.0f, 14, true, 3),
        ThemeBlueprint("orbit-radar", "Orbit Radar", "Tracking sweep green rings on deep nocturnal slate", TECHNOLOGY, true, 162f, 0.88f, 200f, 0.82f, 196f, 0.22f, MINIMAL_RIPPLES, STARS, HEADSET, 0f, 1.35f, 1.15f, 1.1f, 16, true, 5),
        ThemeBlueprint("photon-lab", "Photon Lab", "Optics bench daylight with laser indigo and aqua", TECHNOLOGY, false, 238f, 0.80f, 184f, 0.80f, 224f, 0.16f, VOLUMETRIC_RAYS, SPARKLES, GLASSES, -28f, 1.3f, 1.05f, 1.05f, 14, true, 3),

        // ==========================================
        // 13. OCEAN (14 new themes)
        // ==========================================
        ThemeBlueprint("lagoon-shallows", "Lagoon Shallows", "Crystal turquoise shallows and sunlit sand white", OCEAN, false, 178f, 0.80f, 204f, 0.76f, 180f, 0.26f, OCEAN_CAUSTICS, BUBBLES, GLASSES, 12f, 1.1f, 1.1f, 0.95f, 16, false, 1),
        ThemeBlueprint("abyssal-trench", "Abyssal Trench", "Deep mariana cobalt with bioluminescent aqua", OCEAN, true, 188f, 0.90f, 258f, 0.82f, 212f, 0.36f, OCEAN_CAUSTICS, BUBBLES, STAR_PIN, -10f, 1.1f, 1.2f, 0.9f, 16, false, 1),
        ThemeBlueprint("coral-reef", "Coral Reef", "Warm living coral paired with bright seafoam teal", OCEAN, false, 8f, 0.80f, 176f, 0.78f, 24f, 0.24f, FLUID_BOKEH, BUBBLES, GLASSES, 0f, 1.1f, 1.1f, 0.95f, 16, true, 2),
        ThemeBlueprint("bioluminescent-bay", "Bioluminescent Bay", "Midnight surf glowing with electric teal plankton", OCEAN, true, 172f, 0.92f, 208f, 0.86f, 204f, 0.32f, FLUID_BOKEH, SPARKLES, STAR_PIN, 15f, 1.25f, 1.2f, 1.0f, 18, true, 3),
        ThemeBlueprint("pacific-swell", "Pacific Swell", "Deep slate-navy swells with crisp whitecap accents", OCEAN, true, 204f, 0.84f, 172f, 0.80f, 210f, 0.30f, AURORA_RIBBONS, BUBBLES, SCARF, 8f, 1.15f, 1.15f, 0.9f, 14, true, 2),
        ThemeBlueprint("seafoam-morning", "Seafoam Morning", "Pale tidal foam white with soft aqua & driftwood", OCEAN, false, 172f, 0.72f, 30f, 0.68f, 176f, 0.22f, MINIMAL_RIPPLES, BUBBLES, NONE, 0f, 0.95f, 1.0f, 0.85f, 12, true, 2),
        ThemeBlueprint("kelp-cathedral", "Kelp Cathedral", "Sunbeams piercing deep emerald kelp forests", OCEAN, true, 158f, 0.82f, 48f, 0.82f, 174f, 0.30f, VOLUMETRIC_RAYS, BUBBLES, LEAF_PIN, -22f, 1.0f, 1.15f, 0.85f, 14, true, 4),
        ThemeBlueprint("arctic-floe", "Arctic Floe", "Crisp polar glacier blue over clean ice white", OCEAN, false, 198f, 0.78f, 224f, 0.72f, 198f, 0.24f, PRECIPITATION_RAIN_SNOW, SNOW, SCARF, -8f, 1.0f, 0.95f, 0.85f, 18, true, 3),
        ThemeBlueprint("midnight-kraken", "Midnight Kraken", "Nautical indigo-black with luminous cyan pearls", OCEAN, true, 192f, 0.88f, 336f, 0.80f, 222f, 0.32f, CELESTIAL_ORBITS, BUBBLES, HEADSET, 16f, 1.2f, 1.15f, 0.95f, 15, true, 5),
        ThemeBlueprint("aquamarine-tide", "Aquamarine Tide", "Translucent gem aquamarine over bright sand ivory", OCEAN, false, 168f, 0.78f, 196f, 0.76f, 170f, 0.24f, OCEAN_CAUSTICS, BUBBLES, STAR_PIN, 10f, 1.15f, 1.05f, 0.95f, 16, true, 2),
        ThemeBlueprint("nautical-brass", "Nautical Brass", "Captain's deep navy quarters with gleaming brass", OCEAN, true, 42f, 0.86f, 204f, 0.82f, 218f, 0.30f, COINS_TUMBLE, COINS, GLASSES, 0f, 1.0f, 1.05f, 0.85f, 14, true, 4),
        ThemeBlueprint("pearl-oyster", "Pearl Oyster", "Iridescent shell white with lavender & sea teal", OCEAN, false, 188f, 0.68f, 288f, 0.66f, 200f, 0.16f, LUXURY_PRISM, BUBBLES, STAR_PIN, 18f, 1.0f, 1.0f, 0.8f, 14, true, 3),
        ThemeBlueprint("stormy-fjord", "Stormy Fjord", "Dramatic northern sea slate with silver mist drops", OCEAN, true, 196f, 0.78f, 164f, 0.74f, 208f, 0.26f, PRECIPITATION_RAIN_SNOW, BUBBLES, SCARF, 12f, 1.3f, 1.0f, 1.15f, 20, true, 4),
        ThemeBlueprint("sunlit-cove", "Sunlit Cove", "Mediterranean cobalt water and warm limestone", OCEAN, false, 208f, 0.80f, 38f, 0.80f, 202f, 0.22f, OCEAN_CAUSTICS, SPARKLES, GLASSES, -14f, 1.05f, 1.05f, 0.9f, 15, true, 3),

        // ==========================================
        // 14. ATMOSPHERIC (14 new themes)
        // ==========================================
        ThemeBlueprint("misty-dawn", "Misty Dawn", "Soft rose-amber sunrise breaking through morning fog", ATMOSPHERIC, false, 18f, 0.74f, 216f, 0.68f, 28f, 0.26f, VOLUMETRIC_RAYS, SPARKLES, SCARF, 24f, 0.95f, 1.05f, 0.8f, 12, false, 1),
        ThemeBlueprint("thunderhead-indigo", "Thunderhead Indigo", "Charged storm-cloud navy lit by electric silver", ATMOSPHERIC, true, 216f, 0.84f, 46f, 0.86f, 226f, 0.26f, PRECIPITATION_RAIN_SNOW, STARS, SCARF, 16f, 1.45f, 1.05f, 1.3f, 22, false, 1),
        ThemeBlueprint("alpine-fog", "Alpine Fog", "Cool drifting mountain clouds over pale slate", ATMOSPHERIC, false, 198f, 0.64f, 158f, 0.62f, 200f, 0.18f, FLUID_BOKEH, SNOW, SCARF, 0f, 0.8f, 1.0f, 0.7f, 14, true, 2),
        ThemeBlueprint("amber-haze", "Amber Haze", "Golden hour atmospheric warmth in twilight charcoal", ATMOSPHERIC, true, 36f, 0.86f, 16f, 0.80f, 28f, 0.22f, VOLUMETRIC_RAYS, EMBERS, GLASSES, -30f, 1.0f, 1.1f, 0.8f, 14, true, 2),
        ThemeBlueprint("polar-aurora", "Polar Aurora", "Dancing arctic emerald curtains across starlit sky", ATMOSPHERIC, true, 160f, 0.88f, 278f, 0.80f, 210f, 0.30f, AURORA_RIBBONS, STARS, SCARF, 12f, 1.15f, 1.25f, 0.9f, 16, true, 3),
        ThemeBlueprint("twilight-drizzle", "Twilight Drizzle", "Quiet violet dusk with soft shimmering raindrops", ATMOSPHERIC, true, 256f, 0.78f, 192f, 0.78f, 246f, 0.26f, PRECIPITATION_RAIN_SNOW, BUBBLES, SCARF, 10f, 1.3f, 0.95f, 1.15f, 20, true, 3),
        ThemeBlueprint("cirrus-daylight", "Cirrus Daylight", "High-altitude cobalt sky with wispy cirrus light", ATMOSPHERIC, false, 210f, 0.78f, 34f, 0.76f, 208f, 0.24f, AURORA_RIBBONS, SPARKLES, GLASSES, -14f, 0.95f, 1.05f, 0.85f, 12, true, 2),
        ThemeBlueprint("solar-halo", "Solar Halo", "Ice-crystal atmospheric rings around clean sun-gold", ATMOSPHERIC, false, 44f, 0.82f, 206f, 0.76f, 46f, 0.24f, CELESTIAL_ORBITS, SPARKLES, GLASSES, 0f, 1.0f, 1.1f, 0.85f, 14, true, 4),
        ThemeBlueprint("desert-mirage", "Desert Mirage", "Shimmering heat ripples above pale canyon sand", ATMOSPHERIC, false, 26f, 0.78f, 178f, 0.68f, 36f, 0.30f, AURORA_RIBBONS, EMBERS, GLASSES, 6f, 1.2f, 1.05f, 0.9f, 14, true, 3),
        ThemeBlueprint("velvet-squall", "Velvet Squall", "Deep maritime dusk squall with glowing teal ripples", ATMOSPHERIC, true, 186f, 0.84f, 244f, 0.76f, 208f, 0.28f, MINIMAL_RIPPLES, BUBBLES, SCARF, 0f, 1.2f, 1.1f, 0.95f, 16, true, 4),
        ThemeBlueprint("silver-frost", "Silver Frost", "Still winter morning with crystalline prism light", ATMOSPHERIC, false, 204f, 0.68f, 264f, 0.64f, 208f, 0.18f, LUXURY_PRISM, SNOW, SCARF, 18f, 1.0f, 1.0f, 0.8f, 14, true, 3),
        ThemeBlueprint("volcanic-ash", "Volcanic Ash", "Basalt cloud night lit by glowing magma sparks", ATMOSPHERIC, true, 14f, 0.88f, 42f, 0.86f, 16f, 0.14f, FLUID_BOKEH, EMBERS, NONE, 0f, 1.1f, 1.15f, 0.9f, 16, true, 5),
        ThemeBlueprint("rainforest-steam", "Rainforest Steam", "Rising emerald mist and warm dappled sunrays", ATMOSPHERIC, true, 152f, 0.82f, 50f, 0.82f, 162f, 0.26f, VOLUMETRIC_RAYS, BUBBLES, LEAF_PIN, 28f, 1.05f, 1.15f, 0.85f, 14, true, 4),
        ThemeBlueprint("moonlit-haze", "Moonlit Haze", "Cool silver-indigo mist under soft lunar glow", ATMOSPHERIC, true, 228f, 0.78f, 186f, 0.74f, 232f, 0.26f, FLUID_BOKEH, STARS, STAR_PIN, 0f, 0.9f, 1.15f, 0.8f, 15, true, 3),

        // ==========================================
        // 15. ARTISTIC (14 new themes)
        // ==========================================
        ThemeBlueprint("watercolor-studio", "Watercolor Studio", "Soft cobalt and coral pigment washes on cotton rag", ARTISTIC, false, 214f, 0.76f, 348f, 0.76f, 42f, 0.18f, WATERCOLOR_WASH, SAKURA, GLASSES, 12f, 0.95f, 1.2f, 0.8f, 12, false, 1),
        ThemeBlueprint("ukiyo-wave", "Ukiyo Wave", "Woodblock Prussian blue swells and parchment gold", ARTISTIC, false, 212f, 0.82f, 24f, 0.78f, 44f, 0.26f, OCEAN_CAUSTICS, BUBBLES, SCARF, -10f, 1.15f, 1.15f, 0.9f, 16, false, 1),
        ThemeBlueprint("impasto-ochre", "Impasto Ochre", "Rich oil-palette midnight blue and impasto ochre", ARTISTIC, true, 40f, 0.88f, 212f, 0.82f, 224f, 0.28f, WATERCOLOR_WASH, EMBERS, GLASSES, 18f, 1.0f, 1.2f, 0.85f, 14, true, 2),
        ThemeBlueprint("stained-glass", "Stained Glass", "Cathedral ruby, sapphire, and emerald leadlight", ARTISTIC, true, 346f, 0.86f, 198f, 0.86f, 248f, 0.24f, LUXURY_PRISM, SPARKLES, STAR_PIN, 0f, 1.15f, 1.1f, 0.85f, 16, true, 3),
        ThemeBlueprint("sumi-wash", "Sumi Wash", "Brush-ink charcoal canvas with vermilion seal", ARTISTIC, true, 6f, 0.82f, 40f, 0.74f, 210f, 0.10f, WATERCOLOR_WASH, EMBERS, NONE, -14f, 0.85f, 1.1f, 0.75f, 12, true, 3),
        ThemeBlueprint("gouache-garden", "Gouache Garden", "Opaque teal and marigold brushstrokes on cream", ARTISTIC, false, 174f, 0.76f, 38f, 0.84f, 46f, 0.22f, BOTANICAL_DRIFT, SAKURA, LEAF_PIN, 16f, 1.05f, 1.1f, 0.85f, 15, true, 2),
        ThemeBlueprint("art-deco-gilt", "Art Deco Gilt", "1920s obsidian lacquer and gilded geometric fans", ARTISTIC, true, 44f, 0.88f, 172f, 0.78f, 222f, 0.16f, GEOMETRIC_TESSELLATION, COINS, GLASSES, 0f, 1.15f, 1.0f, 0.9f, 16, true, 4),
        ThemeBlueprint("cubist-azure", "Cubist Azure", "Fractured Mediterranean azure and terracotta planes", ARTISTIC, false, 206f, 0.80f, 16f, 0.78f, 38f, 0.20f, GEOMETRIC_TESSELLATION, COINS, GLASSES, 24f, 1.2f, 1.05f, 0.9f, 15, true, 3),
        ThemeBlueprint("fresco-sky", "Fresco Sky", "Renaissance plaster cream with lapis lazuli blue", ARTISTIC, false, 226f, 0.80f, 34f, 0.78f, 44f, 0.24f, CELESTIAL_ORBITS, SPARKLES, STAR_PIN, 10f, 0.95f, 1.05f, 0.8f, 14, true, 4),
        ThemeBlueprint("pastel-chalk", "Pastel Chalk", "Soft gallery lavender and apricot chalk strokes", ARTISTIC, false, 286f, 0.70f, 22f, 0.76f, 300f, 0.18f, FLUID_BOKEH, SAKURA, SCARF, 0f, 0.95f, 1.15f, 0.8f, 14, true, 2),
        ThemeBlueprint("mosaic-cobalt", "Mosaic Cobalt", "Byzantine midnight blue tiles with gold tesserae", ARTISTIC, true, 224f, 0.86f, 46f, 0.88f, 228f, 0.30f, GEOMETRIC_TESSELLATION, COINS, STAR_PIN, 30f, 1.2f, 1.0f, 0.9f, 18, true, 5),
        ThemeBlueprint("pointillist-bloom", "Pointillist Bloom", "Luminous dappled dots of emerald and rose", ARTISTIC, false, 148f, 0.76f, 336f, 0.76f, 60f, 0.20f, FLUID_BOKEH, SPARKLES, LEAF_PIN, 0f, 1.15f, 1.1f, 0.9f, 20, true, 3),
        ThemeBlueprint("velvet-gallery", "Velvet Gallery", "Exhibition dark charcoal lit by spotlight beams", ARTISTIC, true, 36f, 0.84f, 276f, 0.74f, 240f, 0.14f, VOLUMETRIC_RAYS, SPARKLES, GLASSES, 36f, 1.05f, 1.1f, 0.85f, 14, true, 4),
        ThemeBlueprint("origami-dawn", "Origami Dawn", "Folded paper salmon coral and clean teal ridges", ARTISTIC, false, 12f, 0.78f, 176f, 0.74f, 26f, 0.22f, LUXURY_PRISM, COINS, STAR_PIN, -18f, 1.1f, 1.05f, 0.9f, 14, true, 3),
    )

    private fun scaledLevel(rawTier: Int): Int = when (rawTier) {
        1 -> 1
        2 -> 2
        3 -> 5
        4 -> 10
        5 -> 15
        6 -> 25
        else -> rawTier.coerceAtLeast(1)
    }

    val themes: List<ThemeSpec> = blueprints.map { bp ->
        ThemePaletteBuilder.build(bp.copy(requiredLevel = scaledLevel(bp.requiredLevel)))
    }
}
