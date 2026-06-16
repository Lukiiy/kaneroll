package me.lukiiy.kaneroll

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import kotlin.random.Random

class Listen(val config: Config) : ListenerAdapter() {
    val rollPattern = Regex("""t\s*\(?\s*(\d+)\s*\)?""", RegexOption.IGNORE_CASE)
    val repeatPattern = Regex("""r\s*\(?\s*(\d+)\s*\)?""", RegexOption.IGNORE_CASE)

    override fun onSlashCommandInteraction(e: SlashCommandInteractionEvent) {
        when (e.name) {
            "stats" -> {
                val stats = userStats.computeIfAbsent(e.user.idLong) { UserStats() }

                e.reply("Dados jogados: `${stats.diceRolled.get()}`\nTotal de sucessos: `${stats.successes.get()}`").queue()
            }

            "globalstats" -> e.reply("Total de dados jogados: `${globalDiceRolled.get()}`\nTotal de sucessos: `${globalSuccesses.get()}`").queue()
        }
    }

    override fun onMessageReceived(e: MessageReceivedEvent) {
        val message = e.message
        if (message.author.isBot) return

        val content = message.contentRaw.trim()

        if (!config.exitKey.isNullOrBlank() && content == config.exitKey) {
            message.channel.sendMessage("Encerrando o bot...").queue { e.jda.shutdown() }
            return
        }

        val rollMatch = rollPattern.matchEntire(content)
        val repeatMatch = repeatPattern.matchEntire(content)

        val match = rollMatch ?: repeatMatch ?: return
        val quantity = match.groupValues[1].toIntOrNull()?.coerceAtLeast(1) ?: return

        if (quantity > MAX_DICE) {
            message.channel.sendMessage("A quantidade máxima de dados é $MAX_DICE.").queue()
            return
        }

        val rolls = IntArray(quantity) { Random.nextInt(1, DICE_SIDES + 1) }

        when {
            rollMatch != null -> {
                val rollSuccess = rolls.count { it >= 4 }

                globalSuccesses.addAndGet(rollSuccess.toLong())
                globalDiceRolled.addAndGet(quantity.toLong())

                userStats.computeIfAbsent(message.author.idLong) { UserStats() }.apply {
                    successes.addAndGet(rollSuccess.toLong())
                    diceRolled.addAndGet(quantity.toLong())
                }

                val tag = if (rollSuccess > 1) "Sucessos" else "Sucesso"

                message.channel.sendMessage("**$rollSuccess $tag**\n${quantity}d$DICE_SIDES (${rolls.joinToString(", ")})").queue()
            }

            else -> {
                val repeatedCount = rolls.groupBy { it }.values.sumOf { maxOf(0, it.size - 1) }

                val tag = if (repeatedCount > 1) "Repetições" else "Repetição"

                message.channel.sendMessage("**$repeatedCount $tag**\n(${rolls.joinToString(", ")})").queue()
            }
        }
    }
}