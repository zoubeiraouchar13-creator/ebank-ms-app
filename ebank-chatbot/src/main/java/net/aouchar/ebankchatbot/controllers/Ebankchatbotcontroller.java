package net.aouchar.ebankchatbot.controllers;

import net.aouchar.ebankchatbot.agents.EbankAIAgent;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.stream.Stream;

@RestController
public class Ebankchatbotcontroller {
    private EbankAIAgent ebankAIAgent;

    public Ebankchatbotcontroller(EbankAIAgent ebankAIAgent){
        this.ebankAIAgent = ebankAIAgent;
    }

    @GetMapping("/chat")
    public String chat(@RequestParam(name="query", defaultValue = "Bonjour") String query){
        return ebankAIAgent.chat(new Prompt(query));
    }

    @GetMapping("/chatStream")
    public Flux<String> chatStream(@RequestParam(name="query", defaultValue = "Bonjour") String query){
        return ebankAIAgent.chatStream(new Prompt(query));
    }
}
