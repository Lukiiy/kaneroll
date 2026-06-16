package me.lukiiy.kaneroll

import net.dv8tion.jda.api.events.interaction.command.SlashCommandInteractionEvent
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.hooks.ListenerAdapter
import kotlin.random.Random

class Listen(val config: Config) : ListenerAdapter() {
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

        val quantity = rollPattern.matchEntire(content)?.groupValues?.get(1)?.toIntOrNull()?.coerceAtLeast(1) ?: return

        if (quantity > MAX_DICE) {
            message.channel.sendMessage("A quantidade máxima de dados é ${MAX_DICE}.").queue()
            return
        }

        val rolls = IntArray(quantity) { Random.nextInt(1, DICE_SIDES + 1) }
        val rollSuccess = rolls.count { it >= 4 }

        globalSuccesses.addAndGet(rollSuccess.toLong())
        globalDiceRolled.addAndGet(quantity.toLong())

        userStats.computeIfAbsent(message.author.idLong) { UserStats() }.apply {
            successes.addAndGet(rollSuccess.toLong())
            diceRolled.addAndGet(quantity.toLong())
        }

        message.channel.sendMessage("**$rollSuccess Sucesso(s)**\n${quantity}d$DICE_SIDES (${rolls.joinToString(", ")})").queue()
    }
}