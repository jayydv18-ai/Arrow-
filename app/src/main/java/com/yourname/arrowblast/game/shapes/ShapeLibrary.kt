package com.yourname.arrowblast.game.shapes

import com.yourname.arrowblast.game.model.Cell
import com.yourname.arrowblast.game.model.Direction
import com.yourname.arrowblast.game.model.LevelShape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object ShapeLibrary {

    private data class AsciiTemplate(
        val id: String,
        val name: String,
        val isBoss: Boolean,
        val rows: List<String>
    )

    private val templates: List<AsciiTemplate> = listOf(
        // 1-10: Classics & Geometry
        AsciiTemplate("heart", "Heart", false, listOf(
            "..###...###..",
            ".#####.#####.",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            "....#####....",
            ".....###.....",
            "......#......"
        )),
        AsciiTemplate("star", "Star", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            "..####.####..",
            ".###.....###.",
            "#...........#"
        )),
        AsciiTemplate("diamond", "Diamond", false, listOf(
            "....#####....",
            "...#######...",
            "..#########..",
            ".###########.",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            "....#####....",
            ".....###.....",
            "......#......"
        )),
        AsciiTemplate("hexagon", "Hexagon", false, listOf(
            "...#######...",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######..."
        )),
        AsciiTemplate("octagon", "Octagon", false, listOf(
            "...#######...",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "#############",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######..."
        )),
        AsciiTemplate("cross", "Plus Crest", false, listOf(
            "....#####....",
            "....#####....",
            "....#####....",
            "#############",
            "#############",
            "#############",
            "#############",
            "....#####....",
            "....#####....",
            "....#####...."
        )),
        AsciiTemplate("frame", "Hollow Ring", false, listOf(
            ".###########.",
            "#############",
            "####.....####",
            "###.......###",
            "###.......###",
            "###.......###",
            "###.......###",
            "####.....####",
            "#############",
            ".###########."
        )),
        AsciiTemplate("hourglass", "Hourglass", false, listOf(
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            "....#####....",
            "...#######...",
            "..#########..",
            ".###########.",
            "#############",
            "#############"
        )),
        AsciiTemplate("crescent", "Crescent Moon", false, listOf(
            ".....######..",
            "...#########.",
            "..########...",
            ".#######.....",
            "#######......",
            "#######......",
            "#######......",
            ".#######.....",
            "..########...",
            "...#########.",
            ".....######.."
        )),
        AsciiTemplate("spiral_block", "Spiral Crest", false, listOf(
            "#############",
            "#############",
            "##...........",
            "##..#########",
            "##..#########",
            "##..##.....##",
            "##..##.###.##",
            "##..##.....##",
            "##..#########",
            "##...........",
            "#############"
        )),

        // 11-22: Nature & Flora
        AsciiTemplate("leaf", "Leaf", false, listOf(
            "........####.",
            "......#######",
            "....#########",
            "..###########",
            ".###########.",
            "###########..",
            "#########....",
            ".#######.....",
            "..#####......",
            "...###.......",
            "...#........."
        )),
        AsciiTemplate("maple", "Maple", false, listOf(
            "......#......",
            "....#####....",
            "..#.#####.#..",
            ".###########.",
            "#############",
            ".###########.",
            "..#########..",
            "....#####....",
            "......#......",
            "......#......"
        )),
        AsciiTemplate("clover", "Clover", false, listOf(
            "...###.###...",
            "..####.####..",
            "..#########..",
            ".###########.",
            "#############",
            ".###########.",
            "..####.####..",
            "...###.###...",
            "......#......",
            "......#......"
        )),
        AsciiTemplate("pine", "Pine Tree", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "...#######...",
            "....#####....",
            "..#########..",
            ".###########.",
            "#############",
            ".....###.....",
            ".....###....."
        )),
        AsciiTemplate("oak", "Oak Tree", false, listOf(
            "...#######...",
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            ".....###.....",
            ".....###.....",
            "....#####....",
            "...#######..."
        )),
        AsciiTemplate("tulip", "Tulip", false, listOf(
            ".##...#...##.",
            "###..###..###",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            ".....###.....",
            ".....###.....",
            "...#######...",
            "....#####...."
        )),
        AsciiTemplate("cactus", "Cactus", false, listOf(
            ".....###.....",
            ".##..###..##.",
            "###..###..###",
            "###..###..###",
            "#############",
            ".###########.",
            ".....###.....",
            ".....###.....",
            ".....###.....",
            "....#####...."
        )),
        AsciiTemplate("acorn", "Acorn", false, listOf(
            "......#......",
            "...#######...",
            ".###########.",
            "#############",
            ".###########.",
            ".###########.",
            "..#########..",
            "..#########..",
            "...#######...",
            ".....###....."
        )),
        AsciiTemplate("mushroom", "Mushroom", false, listOf(
            "...#######...",
            ".###########.",
            "#############",
            "#############",
            "#############",
            "....#####....",
            "....#####....",
            "....#####....",
            "...#######...",
            "...#######..."
        )),
        AsciiTemplate("mountain", "Mountain Peak", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "...#######...",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "#############"
        )),
        AsciiTemplate("cloud", "Cloud", false, listOf(
            "....#####....",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "#############",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("snowflake", "Snowflake", false, listOf(
            "..#...#...#..",
            "...#.###.#...",
            "#..#######..#",
            ".###########.",
            "#############",
            ".###########.",
            "#..#######..#",
            "...#.###.#...",
            "..#...#...#.."
        )),

        // 23-36: Animals & Creatures
        AsciiTemplate("cat", "Cat Head", false, listOf(
            ".##.......##.",
            "####.....####",
            "#############",
            "#############",
            "#############",
            ".###########.",
            ".###########.",
            "..#########..",
            "...#######..."
        )),
        AsciiTemplate("owl", "Owl", false, listOf(
            ".##.......##.",
            "#############",
            "#############",
            "#############",
            ".###########.",
            ".###########.",
            "..#########..",
            "..#########..",
            "...##...##..."
        )),
        AsciiTemplate("fish", "Fish", false, listOf(
            "....#####....",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "....#####....",
            ".....###....."
        )),
        AsciiTemplate("whale", "Whale", false, listOf(
            ".....#.#.....",
            "...#######...",
            ".###########.",
            "#############",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            ".......####.."
        )),
        AsciiTemplate("butterfly", "Butterfly", false, listOf(
            "####.....####",
            "#####...#####",
            "######.######",
            ".###########.",
            "..#########..",
            ".###########.",
            "######.######",
            "#####...#####",
            "####.....####"
        )),
        AsciiTemplate("turtle", "Turtle", false, listOf(
            ".....###.....",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..##..#..##..",
            "..##.....##.."
        )),
        AsciiTemplate("duck", "Duck", false, listOf(
            "....####.....",
            "...######....",
            "..#########..",
            "..#######....",
            "...########..",
            ".###########.",
            "#############",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("fox", "Fox", false, listOf(
            "###.......###",
            "####.....####",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            "....#####....",
            ".....###....."
        )),
        AsciiTemplate("rabbit", "Rabbit", false, listOf(
            "..###...###..",
            "..###...###..",
            "..###...###..",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("elephant", "Elephant", false, listOf(
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "###########..",
            "##.#####.####",
            "##.#####...##",
            "##.#####...##"
        )),
        AsciiTemplate("crab", "Crab", false, listOf(
            ".##.......##.",
            "###.......###",
            ".##.#####.##.",
            "..#########..",
            "#############",
            ".###########.",
            ".##..###..##.",
            "#...........#"
        )),
        AsciiTemplate("bird", "Songbird", false, listOf(
            ".......###...",
            "......#####..",
            "....########.",
            "..##########.",
            ".###########.",
            "#############",
            ".###########.",
            "...#######...",
            "....##.##...."
        )),
        AsciiTemplate("bee", "Honeybee", false, listOf(
            "..###...###..",
            ".#####.#####.",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            ".....###....."
        )),
        AsciiTemplate("penguin", "Penguin", false, listOf(
            "....#####....",
            "...#######...",
            "..#########..",
            "..#########..",
            ".###########.",
            "#############",
            ".###########.",
            "..#########..",
            "...###.###..."
        )),

        // 37-50: Objects, Tools & Architecture
        AsciiTemplate("house", "Cottage", false, listOf(
            "......#......",
            "....#####....",
            "..#########..",
            "#############",
            ".###########.",
            ".###########.",
            ".###########.",
            ".###########.",
            ".###########."
        )),
        AsciiTemplate("castle", "Castle Keep", false, listOf(
            "###..###..###",
            "###..###..###",
            "#############",
            "#############",
            "#############",
            "#############",
            "#############",
            "#############",
            "#############"
        )),
        AsciiTemplate("rocket", "Rocket", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "....#####....",
            "....#####....",
            "...#######...",
            "..#########..",
            ".###########.",
            ".###..#..###."
        )),
        AsciiTemplate("sailboat", "Sailboat", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "...#######...",
            "..#########..",
            "......#......",
            "#############",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("anchor", "Anchor", false, listOf(
            ".....###.....",
            "....#####....",
            ".....###.....",
            "..#########..",
            ".....###.....",
            ".#...###...#.",
            "##...###...##",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("key", "Vintage Key", false, listOf(
            "...#####.....",
            "..#######....",
            "..#######....",
            "...#####.....",
            "....###......",
            "....###......",
            "....######...",
            "....###......",
            "....######..."
        )),
        AsciiTemplate("trophy", "Trophy Cup", false, listOf(
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            ".....###.....",
            ".....###.....",
            "..#########.."
        )),
        AsciiTemplate("lantern", "Lantern", false, listOf(
            ".....###.....",
            "...#######...",
            "..#########..",
            "..#########..",
            "..#########..",
            "..#########..",
            "..#########..",
            "...#######...",
            "..#########.."
        )),
        AsciiTemplate("shield", "Shield", false, listOf(
            "#############",
            "#############",
            "#############",
            "#############",
            ".###########.",
            ".###########.",
            "..#########..",
            "...#######...",
            ".....###....."
        )),
        AsciiTemplate("bell", "Bell", false, listOf(
            ".....###.....",
            "....#####....",
            "...#######...",
            "...#######...",
            "..#########..",
            "..#########..",
            ".###########.",
            "#############",
            ".....###....."
        )),
        AsciiTemplate("gem", "Emerald Cut", false, listOf(
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "#############",
            "#############",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("teapot", "Teapot", false, listOf(
            ".....###.....",
            "...#######...",
            ".###########.",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######..."
        )),
        AsciiTemplate("umbrella", "Umbrella", false, listOf(
            ".....###.....",
            "..#########..",
            ".###########.",
            "#############",
            "#############",
            "......#......",
            "......#......",
            "....###......"
        )),
        AsciiTemplate("guitar", "Guitar", false, listOf(
            ".....###.....",
            ".....###.....",
            ".....###.....",
            "...#######...",
            "..#########..",
            "...#######...",
            "..#########..",
            ".###########.",
            "..#########.."
        )),

        // 51-64: Symbols, Letters, Music & Festive
        AsciiTemplate("arrow_crest", "Up Arrow", false, listOf(
            "......#......",
            "....#####....",
            "..#########..",
            "#############",
            "....#####....",
            "....#####....",
            "....#####....",
            "....#####....",
            "....#####...."
        )),
        AsciiTemplate("double_arrow", "Twin Arrows", false, listOf(
            "....#####....",
            "..#########..",
            "#############",
            "....#####....",
            "....#####....",
            "#############",
            "..#########..",
            "....#####...."
        )),
        AsciiTemplate("music_note", "Music Note", false, listOf(
            ".....#######.",
            ".....#######.",
            ".....##...##.",
            ".....##...##.",
            ".....##...##.",
            "..#####..####",
            ".######.#####",
            ".#####..####."
        )),
        AsciiTemplate("bolt", "Lightning", false, listOf(
            ".....######..",
            "....######...",
            "...######....",
            "..########...",
            ".##########..",
            "...#######...",
            "....#####....",
            "...####......",
            "..###........"
        )),
        AsciiTemplate("flame", "Flame", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "...#######...",
            "..#########..",
            ".###########.",
            ".###########.",
            "..#########..",
            "...#######..."
        )),
        AsciiTemplate("letter_a", "Monogram A", false, listOf(
            "....#####....",
            "...#######...",
            "..###...###..",
            ".###.....###.",
            "#############",
            "#############",
            "###.......###",
            "###.......###",
            "###.......###"
        )),
        AsciiTemplate("letter_m", "Monogram M", false, listOf(
            "###.......###",
            "####.....####",
            "#####...#####",
            "######.######",
            "#############",
            "###.#####.###",
            "###..###..###",
            "###.......###",
            "###.......###"
        )),
        AsciiTemplate("letter_s", "Monogram S", false, listOf(
            ".###########.",
            "#############",
            "###..........",
            "#############",
            ".###########.",
            "..........###",
            "#############",
            ".###########."
        )),
        AsciiTemplate("number_7", "Lucky Seven", false, listOf(
            "#############",
            "#############",
            ".........####",
            "........####.",
            ".......####..",
            "......####...",
            ".....####....",
            "....####.....",
            "...####......"
        )),
        AsciiTemplate("number_8", "Infinity Eight", false, listOf(
            "..#########..",
            ".###########.",
            "###.......###",
            ".###########.",
            ".###########.",
            "###.......###",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("bowtie", "Bowtie", false, listOf(
            "##.........##",
            "####.....####",
            "######.######",
            "#############",
            "#############",
            "######.######",
            "####.....####",
            "##.........##"
        )),
        AsciiTemplate("arch", "Portal Arch", false, listOf(
            "...#######...",
            "..#########..",
            ".###########.",
            "#####...#####",
            "####.....####",
            "####.....####",
            "####.....####",
            "####.....####"
        )),
        AsciiTemplate("pacman", "Comet Disc", false, listOf(
            "...#######...",
            ".###########.",
            "#############",
            "#########....",
            "######.......",
            "#########....",
            "#############",
            ".###########.",
            "...#######..."
        )),
        AsciiTemplate("sunburst", "Sunburst", false, listOf(
            "......#......",
            "..#.#####.#..",
            "...#######...",
            ".###########.",
            "#############",
            ".###########.",
            "...#######...",
            "..#.#####.#..",
            "......#......"
        )),

        // 65-70: Special Boss Silhouettes
        AsciiTemplate("boss_crown", "Royal Crown", true, listOf(
            ".#....#....#.",
            "###..###..###",
            "#############",
            "#############",
            "#############",
            "#############",
            ".###########.",
            ".###########.",
            "#############"
        )),
        AsciiTemplate("boss_dragon", "Dragon Crest", true, listOf(
            "..###...###..",
            ".#####.#####.",
            "#############",
            ".###########.",
            "#############",
            "###.#####.###",
            ".###########.",
            "..#########..",
            "...#######..."
        )),
        AsciiTemplate("boss_phoenix", "Phoenix Wings", true, listOf(
            "##....#....##",
            "####.###.####",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            "..####.####..",
            ".###.....###."
        )),
        AsciiTemplate("boss_titan", "Titan Shield", true, listOf(
            ".###########.",
            "#############",
            "#############",
            "#############",
            "#############",
            ".###########.",
            "..#########..",
            "...#######...",
            ".....###....."
        )),
        AsciiTemplate("boss_nova", "Grand Nova", true, listOf(
            "......#......",
            "....#####....",
            "..#.#####.#..",
            ".###########.",
            "#############",
            ".###########.",
            "..#.#####.#..",
            "....#####....",
            "......#......"
        ))
    )

    // 71-105+: Complex Labyrinths, Tight Corridors & Extreme Trial Silhouettes (used from Level 31+)
    private val advancedTemplates: List<AsciiTemplate> = listOf(
        AsciiTemplate("labyrinth_cross", "Labyrinth Cross", false, listOf(
            "....#####....",
            "....##.##....",
            "#############",
            "##...###...##",
            "##.#######.##",
            "##.###.###.##",
            "##.#######.##",
            "##...###...##",
            "#############",
            "....##.##....",
            "....#####...."
        )),
        AsciiTemplate("twin_chambers", "Twin Chambers", false, listOf(
            "#####...#####",
            "#####...#####",
            "##.#######.##",
            "##.#######.##",
            "#############",
            "##.#######.##",
            "##.#######.##",
            "#####...#####",
            "#####...#####"
        )),
        AsciiTemplate("spiral_vault", "Spiral Vault", false, listOf(
            "#############",
            "##.........##",
            "##.#######.##",
            "##.##...##.##",
            "##.##.#.##.##",
            "##.##...##.##",
            "##.#######.##",
            "##.........##",
            "#############"
        )),
        AsciiTemplate("compass_rose", "Compass Rose", false, listOf(
            "......#......",
            ".....###.....",
            "...#.###.#...",
            "..#########..",
            "####.###.####",
            ".###########.",
            "####.###.####",
            "..#########..",
            "...#.###.#...",
            ".....###.....",
            "......#......"
        )),
        AsciiTemplate("pagoda", "Grand Pagoda", false, listOf(
            "......#......",
            "....#####....",
            "..#########..",
            "#############",
            "...#######...",
            ".###########.",
            "#############",
            "..#########..",
            "#############",
            "...##...##..."
        )),
        AsciiTemplate("hourglass_vault", "Locked Hourglass", false, listOf(
            "#############",
            "##.#######.##",
            ".###########.",
            "..###...###..",
            "...#######...",
            "....#####....",
            "...#######...",
            "..###...###..",
            ".###########.",
            "##.#######.##",
            "#############"
        )),
        AsciiTemplate("double_ring", "Nested Rings", false, listOf(
            "..#########..",
            ".###########.",
            "###.......###",
            "##..#####..##",
            "##.#######.##",
            "##..#####..##",
            "###.......###",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("maze_gate", "Fortress Gate", false, listOf(
            "###..###..###",
            "#############",
            "##...###...##",
            "##.#######.##",
            "#############",
            "#####...#####",
            "####.....####",
            "#############",
            "####.....####"
        )),
        AsciiTemplate("gear_crest", "Clockwork Gear", false, listOf(
            "...##...##...",
            "..#########..",
            ".###..#..###.",
            "####.###.####",
            "##.#######.##",
            "####.###.####",
            ".###..#..###.",
            "..#########..",
            "...##...##..."
        )),
        AsciiTemplate("serpent_coil", "Serpent Coil", false, listOf(
            "###########..",
            "#############",
            "##.........##",
            "##..#######..",
            "##..#########",
            "##.........##",
            "#########..##",
            "#########..##",
            ".............",
            "#############"
        )),
        AsciiTemplate("trident", "Royal Trident", false, listOf(
            ".#....#....#.",
            ".#....#....#.",
            "###..###..###",
            "#############",
            ".###########.",
            ".....###.....",
            ".....###.....",
            "...#######...",
            ".....###....."
        )),
        AsciiTemplate("caldera", "Caldera Crater", false, listOf(
            "...#######...",
            ".###########.",
            "####.....####",
            "###..###..###",
            "###..###..###",
            "####.....####",
            ".###########.",
            "...#######..."
        )),
        AsciiTemplate("bridge_keep", "Twin Bridges", false, listOf(
            "#####...#####",
            "#####...#####",
            "#############",
            "##....#....##",
            "#############",
            "##....#....##",
            "#############",
            "#####...#####",
            "#####...#####"
        )),
        AsciiTemplate("maze_helix", "Helix Knot", false, listOf(
            "..#########..",
            ".####...####.",
            "###..###..###",
            "###.#####.###",
            ".###.###.###.",
            "###.#####.###",
            "###..###..###",
            ".####...####.",
            "..#########.."
        )),
        AsciiTemplate("courtyard", "Inner Courtyard", false, listOf(
            "#############",
            "#############",
            "##..#####..##",
            "##..#...#..##",
            "##..#.#.#..##",
            "##..#...#..##",
            "##..#####..##",
            "#############",
            "#############"
        )),
        AsciiTemplate("anchor_vault", "Iron Anchor", false, listOf(
            "....#####....",
            "...##...##...",
            "....#####....",
            ".###########.",
            ".....###.....",
            "##...###...##",
            "###..###..###",
            ".###########.",
            "..#########.."
        )),
        AsciiTemplate("keyhole", "Grand Keyhole", false, listOf(
            "...#######...",
            "..#########..",
            ".###########.",
            ".####...####.",
            "..#########..",
            "....#####....",
            "...#######...",
            "..#########..",
            "..#########.."
        )),
        AsciiTemplate("obsidian_star", "Obsidian Star", false, listOf(
            "......#......",
            "....#####....",
            "..#########..",
            "#############",
            "..###...###..",
            ".###..#..###.",
            "..###...###..",
            "#############",
            "..#########..",
            "....#####....",
            "......#......"
        )),
        AsciiTemplate("honeycomb", "Honeycomb", false, listOf(
            "..###...###..",
            ".#####.#####.",
            ".##.###.##.#.",
            "#############",
            ".###.###.###.",
            "#############",
            ".##.###.##.#.",
            ".#####.#####.",
            "..###...###.."
        )),
        AsciiTemplate("infinity_lock", "Infinity Lock", false, listOf(
            ".####...####.",
            "######.######",
            "##..##.##..##",
            "#############",
            "##..##.##..##",
            "######.######",
            ".####...####."
        )),
        AsciiTemplate("citadel_tower", "Citadel Spire", false, listOf(
            "......#......",
            ".....###.....",
            "....#####....",
            "...###.###...",
            "..#########..",
            "..##..#..##..",
            ".###########.",
            "#############",
            "####..#..####"
        )),
        AsciiTemplate("diamond_maze", "Diamond Vault", false, listOf(
            "......#......",
            "....#####....",
            "..###...###..",
            ".####.#.####.",
            "#####...#####",
            ".####.#.####.",
            "..###...###..",
            "....#####....",
            "......#......"
        )),
        AsciiTemplate("prism_lattice", "Prism Lattice", false, listOf(
            "#############",
            "###..###..###",
            "#############",
            "..###...###..",
            "#############",
            "###..###..###",
            "#############"
        )),
        AsciiTemplate("maze_omega", "Omega Crest", false, listOf(
            "...#######...",
            ".###########.",
            "###.......###",
            "##.........##",
            "###.......###",
            ".###.....###.",
            "..###...###..",
            "#####...#####",
            "#####...#####"
        )),
        AsciiTemplate("wind_rose", "Windmill", false, listOf(
            "######.......",
            "######...####",
            "....##...####",
            "..#########..",
            "#############",
            "..#########..",
            "####...##....",
            "####...######",
            ".......######"
        )),
        AsciiTemplate("shield_vault", "Aegis Vault", false, listOf(
            "#############",
            "##..#####..##",
            "#############",
            "###..###..###",
            ".###########.",
            "..###...###..",
            "...#######...",
            "....#####....",
            ".....###....."
        )),
        AsciiTemplate("chalice", "Golden Chalice", false, listOf(
            "#############",
            "##.#######.##",
            ".###########.",
            "..#########..",
            "....#####....",
            ".....###.....",
            ".....###.....",
            "...#######...",
            ".###########."
        )),
        AsciiTemplate("sun_temple", "Sun Temple", false, listOf(
            "..#...#...#..",
            "..#########..",
            "###..###..###",
            "#############",
            "###.##.##.###",
            "#############",
            "###..###..###",
            "..#########..",
            "..#...#...#.."
        )),
        AsciiTemplate("archipelago", "Twin Islands", false, listOf(
            "######..#####",
            "######..#####",
            ".#####..####.",
            "..#########..",
            "....#####....",
            "..#########..",
            ".####..#####.",
            "#####..######",
            "#####..######"
        )),
        AsciiTemplate("chevron", "Double Chevron", false, listOf(
            "......#......",
            "....#####....",
            "..#########..",
            "#####...#####",
            "###.......###",
            "....#####....",
            "..#########..",
            "#####...#####",
            "###.......###"
        )),
        AsciiTemplate("crown_maze", "Emperor Maze", true, listOf(
            "#...#####...#",
            "##..#####..##",
            "#############",
            "##.#######.##",
            "#############",
            "###..###..###",
            "#############",
            ".###########.",
            "#############"
        )),
        AsciiTemplate("omega_boss", "Omega Citadel", true, listOf(
            "..#########..",
            ".###########.",
            "###..###..###",
            "#############",
            "##.#######.##",
            "#############",
            "###..###..###",
            ".###########.",
            "####.....####"
        ))
    )

    val templateCount: Int get() = templates.size + advancedTemplates.size

    fun shapeForLevel(
        levelNumber: Int,
        targetLongSide: Int,
        isBoss: Boolean,
        previousBaseId: String? = null
    ): LevelShape {
        // Preserve Levels 1..30 shapes & selection logic 100% identically
        if (levelNumber <= 30) {
            val pool = if (isBoss) {
                templates.filter { it.isBoss }
            } else {
                templates.filter { !it.isBoss }
            }

            if (!isBoss && levelNumber > 8 && levelNumber % 6 == 0 && previousBaseId != "procedural_$levelNumber") {
                return generateProceduralMandala(levelNumber, targetLongSide)
            }

            val index = deterministicIndex(levelNumber, pool.size)
            var picked = pool[index]
            if (picked.id == previousBaseId && pool.size > 1) {
                picked = pool[(index + 1) % pool.size]
            }

            val variant = ((levelNumber * 2654435761L) ushr 4).toInt()
            val rotSteps = if (levelNumber <= 4) 0 else abs(variant) % 4
            val mirror = levelNumber > 6 && (abs(variant / 4) % 2 == 1)

            val baseRows = transformAscii(picked.rows, rotSteps, mirror)
            val scaledMask = scaleAsciiToMask(baseRows, targetLongSide)
            val largest = keepLargestConnectedComponent(scaledMask.mask, scaledMask.width, scaledMask.height)
            val trimmed = trimMask(largest, scaledMask.width, scaledMask.height)

            return LevelShape(
                id = "${picked.id}_r${rotSteps}_m${if (mirror) 1 else 0}",
                name = picked.name,
                width = trimmed.width,
                height = trimmed.height,
                mask = trimmed.mask,
                isBoss = isBoss
            )
        }

        // Levels 31..100+ combine classic + advanced labyrinth templates + procedural labyrinths
        if (!isBoss && levelNumber % 5 == 0 && previousBaseId != "procedural_lab_$levelNumber") {
            return generateProceduralLabyrinth(levelNumber, targetLongSide)
        }
        if (!isBoss && levelNumber % 6 == 0 && previousBaseId != "procedural_$levelNumber") {
            return generateProceduralMandala(levelNumber, targetLongSide)
        }

        val combinedPool = if (isBoss) {
            (templates + advancedTemplates).filter { it.isBoss }
        } else {
            (advancedTemplates + templates).filter { !it.isBoss }
        }

        val index = if (isBoss) {
            deterministicIndex(levelNumber + 3, combinedPool.size)
        } else {
            // Map 31..100 cleanly across the advanced templates first so every level gets fresh geometry
            val advOffset = levelNumber - 31
            if (advOffset < combinedPool.size) advOffset else deterministicIndex(levelNumber, combinedPool.size)
        }

        var picked = combinedPool[index]
        if (picked.id == previousBaseId && combinedPool.size > 1) {
            picked = combinedPool[(index + 1) % combinedPool.size]
        }

        val variant = ((levelNumber * 2654435761L) ushr 4).toInt()
        val rotSteps = abs(variant + levelNumber) % 4
        val mirror = (abs(variant / 4 + levelNumber) % 2) == 1

        val baseRows = transformAscii(picked.rows, rotSteps, mirror)
        val scaledMask = scaleAsciiToMask(baseRows, targetLongSide)
        val largest = keepLargestConnectedComponent(scaledMask.mask, scaledMask.width, scaledMask.height)
        val trimmed = trimMask(largest, scaledMask.width, scaledMask.height)

        return LevelShape(
            id = "${picked.id}_r${rotSteps}_m${if (mirror) 1 else 0}_l$levelNumber",
            name = picked.name,
            width = trimmed.width,
            height = trimmed.height,
            mask = trimmed.mask,
            isBoss = isBoss
        )
    }

    fun baseIdOf(shapeId: String): String = shapeId.substringBefore("_r")

    private fun deterministicIndex(levelNumber: Int, size: Int): Int {
        if (levelNumber <= size) return (levelNumber - 1) % size
        var x = levelNumber.toLong() * 0x9E3779B97F4A7C15uL.toLong()
        x = (x xor (x ushr 30)) * 0xBF58476D1CE4E5B9uL.toLong()
        x = x xor (x ushr 27)
        return ((x ushr 1) % size.toLong()).toInt().coerceIn(0, size - 1)
    }

    private fun transformAscii(rows: List<String>, rotSteps: Int, mirror: Boolean): List<String> {
        val h = rows.size
        val w = rows.maxOfOrNull { it.length } ?: 1
        var grid = Array(h) { y ->
            BooleanArray(w) { x ->
                val row = rows[y]
                x < row.length && row[x] == '#'
            }
        }
        if (mirror) {
            for (y in grid.indices) {
                grid[y].reverse()
            }
        }
        repeat(rotSteps % 4) {
            val ch = grid.size
            val cw = grid[0].size
            val rotated = Array(cw) { ny ->
                BooleanArray(ch) { nx ->
                    grid[ch - 1 - nx][ny]
                }
            }
            grid = rotated
        }
        return grid.map { row ->
            buildString(row.size) {
                for (b in row) append(if (b) '#' else '.')
            }
        }
    }

    private data class MaskBox(val width: Int, val height: Int, val mask: BooleanArray)

    private fun scaleAsciiToMask(rows: List<String>, targetLongSide: Int): MaskBox {
        val srcH = rows.size.coerceAtLeast(1)
        val srcW = rows.maxOfOrNull { it.length }?.coerceAtLeast(1) ?: 1
        val longSrc = max(srcW, srcH)
        val dstLong = targetLongSide.coerceIn(14, 40)

        val dstW: Int
        val dstH: Int
        if (srcW >= srcH) {
            dstW = dstLong
            dstH = max(8, ((srcH.toDouble() / srcW) * dstLong).roundToInt())
        } else {
            dstH = dstLong
            dstW = max(8, ((srcW.toDouble() / srcH) * dstLong).roundToInt())
        }

        val mask = BooleanArray(dstW * dstH)
        for (y in 0 until dstH) {
            val sy = min(srcH - 1, ((y + 0.5) * srcH / dstH).toInt())
            val line = rows[sy]
            for (x in 0 until dstW) {
                val sx = min(srcW - 1, ((x + 0.5) * srcW / dstW).toInt())
                mask[y * dstW + x] = sx < line.length && line[sx] == '#'
            }
        }

        // Smooth single-cell thin bridges slightly so snakes always have room to turn
        val smoothed = mask.copyOf()
        for (y in 1 until dstH - 1) {
            for (x in 1 until dstW - 1) {
                if (!mask[y * dstW + x]) {
                    var n = 0
                    if (mask[(y - 1) * dstW + x]) n++
                    if (mask[(y + 1) * dstW + x]) n++
                    if (mask[y * dstW + (x - 1)]) n++
                    if (mask[y * dstW + (x + 1)]) n++
                    if (n >= 3) smoothed[y * dstW + x] = true
                }
            }
        }
        return MaskBox(dstW, dstH, smoothed)
    }

    private fun generateProceduralMandala(levelNumber: Int, targetLongSide: Int): LevelShape {
        val size = targetLongSide.coerceIn(16, 40)
        val half = size / 2.0
        val mask = BooleanArray(size * size)
        val lobes = 4 + (levelNumber % 5) // 4..8 symmetry
        val phase = (levelNumber * 0.73) % (Math.PI * 2)
        val hollowCenter = (levelNumber % 12 == 0)

        for (y in 0 until size) {
            for (x in 0 until size) {
                val nx = (x + 0.5 - half) / half
                val ny = (y + 0.5 - half) / half
                val r = kotlin.math.hypot(nx, ny)
                val theta = kotlin.math.atan2(ny, nx)
                val maxR = 0.78 + 0.18 * cos(lobes * theta + phase) + 0.08 * sin((lobes / 2.0) * theta)
                val minR = if (hollowCenter) 0.24 else 0.0
                mask[y * size + x] = r in minR..maxR
            }
        }

        val largest = keepLargestConnectedComponent(mask, size, size)
        val trimmed = trimMask(largest, size, size)
        return LevelShape(
            id = "procedural_$levelNumber",
            name = "Mandala ${lobes}x",
            width = trimmed.width,
            height = trimmed.height,
            mask = trimmed.mask,
            isBoss = false
        )
    }

    private fun generateProceduralLabyrinth(levelNumber: Int, targetLongSide: Int): LevelShape {
        val size = targetLongSide.coerceIn(24, 40)
        val mask = BooleanArray(size * size) { true }

        // Carve deterministic symmetrical courtyards & tight maze alcoves for challenging routing
        val style = (levelNumber / 5) % 4
        val mid = size / 2
        val gap = max(2, size / 7)

        for (y in 0 until size) {
            for (x in 0 until size) {
                val dx = abs(x - mid)
                val dy = abs(y - mid)
                val carve = when (style) {
                    0 -> {
                        // Concentric courtyard ring with staggered bridge notches
                        val inInnerHole = dx in 2..gap && dy in 2..gap
                        val cornerNotch = (x < 3 || x >= size - 3) && (y < 3 || y >= size - 3) && ((x + y) % 2 == 0)
                        inInnerHole || cornerNotch
                    }
                    1 -> {
                        // Four symmetric quadrant pockets connected by tight central crossways
                        val qx = dx in (gap + 1)..(mid - 3)
                        val qy = dy in (gap + 1)..(mid - 3)
                        qx && qy && (dx % 4 != 0 || dy % 4 != 0)
                    }
                    2 -> {
                        // Stepped diamond silhouette with twin side chambers
                        (dx + dy > size - 4) || (dx in 2..gap && dy == mid - 3)
                    }
                    else -> {
                        // Twin wing bays & central gate aperture
                        val midBay = dy in 1..2 && dx in (mid - 4)..(mid - 2)
                        val outerBay = dx in 1..2 && (y < 2 || y >= size - 2)
                        midBay || outerBay
                    }
                }
                if (carve) mask[y * size + x] = false
            }
        }

        val largest = keepLargestConnectedComponent(mask, size, size)
        val trimmed = trimMask(largest, size, size)
        return LevelShape(
            id = "procedural_lab_$levelNumber",
            name = "Labyrinth #$levelNumber",
            width = trimmed.width,
            height = trimmed.height,
            mask = trimmed.mask,
            isBoss = false
        )
    }

    fun keepLargestConnectedComponent(mask: BooleanArray, width: Int, height: Int): BooleanArray {
        val visited = BooleanArray(width * height)
        var bestComponent = emptyList<Int>()
        val queue = IntArray(width * height)

        for (i in mask.indices) {
            if (!mask[i] || visited[i]) continue
            var head = 0
            var tail = 0
            queue[tail++] = i
            visited[i] = true
            val comp = ArrayList<Int>()
            while (head < tail) {
                val cur = queue[head++]
                comp.add(cur)
                val cx = cur % width
                val cy = cur / width
                if (cx > 0) {
                    val ni = cur - 1
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true; queue[tail++] = ni
                    }
                }
                if (cx + 1 < width) {
                    val ni = cur + 1
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true; queue[tail++] = ni
                    }
                }
                if (cy > 0) {
                    val ni = cur - width
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true; queue[tail++] = ni
                    }
                }
                if (cy + 1 < height) {
                    val ni = cur + width
                    if (mask[ni] && !visited[ni]) {
                        visited[ni] = true; queue[tail++] = ni
                    }
                }
            }
            if (comp.size > bestComponent.size) {
                bestComponent = comp
            }
        }

        val out = BooleanArray(width * height)
        for (idx in bestComponent) out[idx] = true
        return out
    }

    private fun trimMask(mask: BooleanArray, width: Int, height: Int): MaskBox {
        var minX = width
        var maxX = -1
        var minY = height
        var maxY = -1
        for (y in 0 until height) {
            for (x in 0 until width) {
                if (mask[y * width + x]) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        if (maxX < minX || maxY < minY) {
            return MaskBox(1, 1, booleanArrayOf(true))
        }
        val nw = maxX - minX + 1
        val nh = maxY - minY + 1
        val out = BooleanArray(nw * nh)
        for (y in 0 until nh) {
            for (x in 0 until nw) {
                out[y * nw + x] = mask[(minY + y) * width + (minX + x)]
            }
        }
        return MaskBox(nw, nh, out)
    }

    fun isConnected(mask: BooleanArray, width: Int, height: Int): Boolean {
        val total = mask.count { it }
        if (total == 0) return false
        return keepLargestConnectedComponent(mask, width, height).count { it } == total
    }

    fun listActiveCells(shape: LevelShape): List<Cell> {
        val list = ArrayList<Cell>(shape.activeCellCount)
        for (y in 0 until shape.height) {
            for (x in 0 until shape.width) {
                if (shape.isInside(x, y)) list.add(Cell(x, y))
            }
        }
        return list
    }
}
