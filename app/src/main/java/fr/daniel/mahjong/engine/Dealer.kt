package fr.daniel.mahjong.engine

import kotlin.random.Random

/** Une distribution : la face de chaque emplacement et une suite de coups qui vide le plateau. */
class Deal(val faces: IntArray, val solution: List<IntArray>)

/**
 * Résultat d'un remélange ; [guaranteed] est faux si aucune solution n'a pu être garantie.
 * [solution] est la suite de groupes prévue (null pour le repli sans garantie).
 */
class Reshuffle(val faces: IntArray, val guaranteed: Boolean, val solution: List<IntArray>?)

/**
 * Distribue les faces pour que la partie soit toujours gagnable.
 *
 * Principe : on joue d'abord une partie « à vide » sur les emplacements, en retirant des groupes
 * de tuiles libres (2 en mode paires, 3 en mode triple). Chaque groupe reçoit ensuite des faces
 * identiques. Rejouer ces groupes dans l'ordre vide forcément le plateau.
 */
object Dealer {
    const val MAX_ATTEMPTS = 500

    fun deal(board: Board, mode: GameMode, random: Random): Deal {
        val k = mode.groupSize
        require(board.size % k == 0) { "${board.size} tuiles : pas un multiple de $k" }
        val all = BooleanArray(board.size) { true }
        val units = buildUnits(board.size, mode, random)
        repeat(MAX_ATTEMPTS) {
            val groups = plan(board, all, units.map { it.size }, random) ?: return@repeat
            val faces = IntArray(board.size)
            assign(groups, units, faces, random)
            return Deal(faces, groups)
        }
        throw IllegalStateException("Plateau « ${board.layout.id} » impossible à distribuer")
    }

    /**
     * Remélange les faces des tuiles encore présentes.
     *
     * En mode triple, [barFaces] contient les faces de la barre : les premiers groupes
     * complètent ces sortes pour que la barre puisse se vider.
     */
    fun reshuffle(
        board: Board,
        faces: IntArray,
        present: BooleanArray,
        mode: GameMode,
        barFaces: List<Int>,
        barCapacity: Int,
        random: Random,
    ): Reshuffle {
        val indices = (0 until board.size).filter { present[it] }
        val units = reshuffleUnits(indices.map { faces[it] }, mode, barFaces, random)
        if (units != null) {
            repeat(MAX_ATTEMPTS) {
                val groups = plan(board, present, units.map { it.size }, random) ?: return@repeat
                val result = faces.copyOf()
                assign(groups, units, result, random)
                val barOk = mode == GameMode.PAIRS || barFits(units, barFaces.size, barCapacity)
                return Reshuffle(result, guaranteed = barOk, solution = groups)
            }
        }
        // Repli : simple permutation, sans garantie de solution.
        val result = faces.copyOf()
        val shuffled = indices.map { faces[it] }.shuffled(random)
        indices.forEachIndexed { n, i -> result[i] = shuffled[n] }
        return Reshuffle(result, guaranteed = false, solution = null)
    }

    /**
     * Joue une partie à vide : retire successivement des groupes de tuiles libres de tailles
     * [sizes]. Renvoie les groupes, ou null si on se retrouve bloqué.
     */
    internal fun plan(
        board: Board,
        present: BooleanArray,
        sizes: List<Int>,
        random: Random,
    ): List<IntArray>? {
        val p = present.copyOf()
        val groups = ArrayList<IntArray>(sizes.size)
        for (size in sizes) {
            val free = (0 until board.size).filter { board.isFree(it, p) }
            if (free.size < size) return null
            val group = pickWeighted(free, size, board, random)
            group.forEach { p[it] = false }
            groups += group
        }
        return groups
    }

    /** Favorise les tuiles hautes pour éviter de laisser des piles isolées en fin de partie. */
    private fun pickWeighted(free: List<Int>, size: Int, board: Board, random: Random): IntArray {
        val candidates = free.toMutableList()
        return IntArray(size) {
            val weights = candidates.map { 1 + 2 * board.positions[it].z }
            var r = random.nextInt(weights.sum())
            var chosen = 0
            while (r >= weights[chosen]) {
                r -= weights[chosen]
                chosen++
            }
            candidates.removeAt(chosen)
        }
    }

    private fun assign(groups: List<IntArray>, units: List<IntArray>, faces: IntArray, random: Random) {
        groups.forEachIndexed { g, group ->
            val unitFaces = units[g].toMutableList().shuffled(random)
            group.forEachIndexed { n, index -> faces[index] = unitFaces[n] }
        }
    }

    /**
     * Groupes de faces identiques pour une nouvelle partie. Les 36 sortes sont parcourues dans
     * un ordre aléatoire, puis on recommence : toutes les sortes apparaissent à peu près autant.
     * Avec 144 tuiles en mode paires, on obtient exactement le jeu traditionnel.
     */
    internal fun buildUnits(tileCount: Int, mode: GameMode, random: Random): List<IntArray> {
        val k = mode.groupSize
        val bags = HashMap<Int, ArrayDeque<Int>>()
        fun drawFace(kind: Int): Int {
            val faces = TileFaces.facesOfKind(kind)
            if (faces.size == 1) return faces[0]
            val bag = bags.getOrPut(kind) { ArrayDeque() }
            if (bag.isEmpty()) bag.addAll(faces.shuffled(random))
            return bag.removeFirst()
        }

        var cycle = emptyList<Int>()
        return List(tileCount / k) { u ->
            if (u % TileFaces.KIND_COUNT == 0) cycle = (0 until TileFaces.KIND_COUNT).shuffled(random)
            val kind = cycle[u % TileFaces.KIND_COUNT]
            IntArray(k) { drawFace(kind) }
        }
    }

    /** Regroupe les faces restantes par sorte ; null si les nombres ne permettent aucun groupe. */
    private fun reshuffleUnits(
        boardFaces: List<Int>,
        mode: GameMode,
        barFaces: List<Int>,
        random: Random,
    ): List<IntArray>? {
        val k = mode.groupSize
        val byKind = boardFaces.groupBy { TileFaces.kind(it) }
        val barCount = barFaces.groupingBy { TileFaces.kind(it) }.eachCount()
        val priority = mutableListOf<IntArray>()
        val regular = mutableListOf<IntArray>()

        if (barCount.keys.any { it !in byKind }) return null
        for ((kind, list) in byKind) {
            var rest = list.shuffled(random)
            val inBar = (barCount[kind] ?: 0) % 3
            if (mode == GameMode.TRIPLE && inBar != 0) {
                val need = 3 - inBar
                if (rest.size < need) return null
                priority += rest.take(need).toIntArray()
                rest = rest.drop(need)
            }
            if (rest.size % k != 0) return null
            rest.chunked(k).forEach { regular += it.toIntArray() }
        }
        priority.sortBy { it.size }
        regular.shuffle(random)
        return priority + regular
    }

    /** Vérifie que la barre ne déborde jamais en jouant les groupes dans l'ordre. */
    private fun barFits(units: List<IntArray>, barSize: Int, capacity: Int): Boolean {
        var bar = barSize
        for (unit in units) {
            if (bar + unit.size > capacity) return false
            bar = bar + unit.size - 3
        }
        return true
    }
}
