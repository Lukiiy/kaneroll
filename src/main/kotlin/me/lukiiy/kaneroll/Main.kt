package me.lukiiy.kaneroll

import net.dv8tion.jda.api.JDABuilder
import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import net.dv8tion.jda.api.interactions.commands.build.Commands
import net.dv8tion.jda.api.requests.GatewayIntent
import org.tomlj.Toml
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.random.Random

private const val MAX_DICE = 32
private const val DICE_SIDES = 6

private data class Config(val token: String, val exitKey: String?)
private data class UserStats(val successes: AtomicLong = AtomicLong(0), val diceRolled: AtomicLong = AtomicLong(0))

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
    val globalSuccesses = AtomicLong(0)
    val globalDiceRolled = AtomicLong(0)
    val userStats = ConcurrentHashMap<Long, UserStats>()
    val rollPattern = Regex("""r\s*\(?\s*(\d+)\s*\)?""", RegexOption.IGNORE_CASE)

    val jda = JDABuilder.createDefault(config.token)
        .enableIntents(GatewayIntent.MESSAGE_CONTENT)
        .addEventListeners(object : ListenerAdapter() {
            override fun onSlashCommandInteraction(event: SlashCommandInteractionEvent) {
                when (event.name) {
                    "stats" -> {
                        val stats = userStats.computeIfAbsent(event.user.idLong) { UserStats() }

                        event.reply("Dados jogados: `${stats.diceRolled.get()}`\nTotal de sucessos: `${stats.successes.get()}`").queue()
                    }

                    "globalstats" -> event.reply("Total de dados jogados: `${globalDiceRolled.get()}`\nTotal de sucessos: `${globalSuccesses.get()}`").queue()
                }
            }

            override fun onMessageReceived(event: MessageReceivedEvent) {
                val message = event.message
                if (message.author.isBot) return

                val content = message.contentRaw.trim()

                if (!config.exitKey.isNullOrBlank() && content == config.exitKey) {
                    message.channel.sendMessage("Encerrando o bot...").queue { event.jda.shutdown() }
                    return
                }

                val quantity = rollPattern.matchEntire(content)?.groupValues?.get(1)?.toIntOrNull()?.coerceAtLeast(1) ?: return

                if (quantity > MAX_DICE) {
                    message.channel.sendMessage("A quantidade máxima de dados é ${MAX_DICE}.").queue()
                    return
                }

                val rolls = IntArray(quantity) { Random.nextInt(1, DICE_SIDES + 1) }
                val rollSuccess = rolls.count { it >= 5 }

                globalSuccesses.addAndGet(rollSuccess.toLong())
                globalDiceRolled.addAndGet(quantity.toLong())

                userStats.computeIfAbsent(message.author.idLong) { UserStats() }.apply {
                    successes.addAndGet(rollSuccess.toLong())
                    diceRolled.addAndGet(quantity.toLong())
                }

                message.channel.sendMessage("**$rollSuccess Sucesso(s)**\n${quantity}d$DICE_SIDES (${rolls.joinToString(", ")})").queue()
            }
        }).build()

    jda.awaitReady()
    jda.updateCommands().addCommands(Commands.slash("stats", "Mostrar suas estatísticas de rolagem"), Commands.slash("globalstats", "Mostrar estatísticas de rolagem global")).queue()
}