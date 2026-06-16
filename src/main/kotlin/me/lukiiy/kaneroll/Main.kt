package me.lukiiy.kaneroll

import net.dv8tion.jda.api.JDABuilder
import net.dv8tion.jda.api.interactions.commands.build.Commands
import net.dv8tion.jda.api.requests.GatewayIntent
import net.dv8tion.jda.api.utils.ChunkingFilter
import net.dv8tion.jda.api.utils.MemberCachePolicy
import org.tomlj.Toml
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

const val MAX_DICE = 32
const val DICE_SIDES = 6

val globalSuccesses = AtomicLong(0)
val globalDiceRolled = AtomicLong(0)
val userStats = ConcurrentHashMap<Long, UserStats>()
val rollPattern = Regex("""r\s*\(?\s*(\d+)\s*\)?""", RegexOption.IGNORE_CASE)

data class Config(val token: String, val exitKey: String?)
data class UserStats(val successes: AtomicLong = AtomicLong(0), val diceRolled: AtomicLong = AtomicLong(0))

private fun loadConfig(path: Path = Path.of("config.toml")): Config {
    if (!Files.exists(path)) error("config.toml não encontrado")

    val parsed = Toml.parse(path)

    val errors = parsed.errors()
    if (errors.isNotEmpty()) error("Arquivo TOML inválido: ${errors.joinToString(separator = "; ")}")

    val token = parsed.getString("discord.token")?.trim().orEmpty()
    if (token.isBlank()) error("Token não inserido")

    return Config(token, parsed.getString("keys.exit")?.trim()?.takeIf { it.isNotBlank() })
}

fun main() {
    val config = loadConfig()

    JDABuilder.createLight(config.token)
        .enableIntents(GatewayIntent.MESSAGE_CONTENT)
        .setMemberCachePolicy(MemberCachePolicy.NONE)
        .setChunkingFilter(ChunkingFilter.NONE)
        .addEventListeners(Listen(config))
        .build()
        .apply {
            awaitReady()
            updateCommands().addCommands(
                Commands.slash("stats", "Mostrar suas estatísticas de rolagem"),
                Commands.slash("globalstats", "Mostrar estatísticas de rolagem global")
            ).queue()
        }
}