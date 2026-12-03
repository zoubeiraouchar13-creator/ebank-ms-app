package net.aouchar.ebankchatbot.agents;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;


@Service
public class EbankAIAgent {
    private ChatClient chatClient;

    public EbankAIAgent(ChatClient.Builder chatClient, ToolCallbackProvider tools, ChatMemory chatMemory){
        this.chatClient = chatClient
                .defaultSystem("""
                        Tu es un assistant qui se charge de répondre aux questions
                        de l'utilisateur à propos des clients et des comptes bancaires en fonction du context fourni.
                        Si aucun context n'est fourni, répond avec JE NE SAIS PAS.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultToolCallbacks(tools)
                .build();
    }

    public String chat(Prompt prompt){
        return chatClient.prompt(prompt).call().content();
    }

    public Flux<String> chatStream(Prompt prompt){
        return chatClient.prompt(prompt).stream().content();
    }

    // Spring AI 2.x : MessageChatMemoryAdvisor exige un identifiant de conversation
    public String chat(String conversationId, Prompt prompt){
        return chatClient.prompt(prompt)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call().content();
    }
}
