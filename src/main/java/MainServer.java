import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

public class MainServer {
    private static final int PORT = 7000;
    private static final Set<String> registeredUsers = ConcurrentHashMap.newKeySet();

    // Кто кому дарит: Ключ (Тайный друг) -> Значение (Подопечный)
    private static final Map<String, String> pairs = new ConcurrentHashMap<>();
    // Ящики подсказок: Ник подопечного -> Список анонимных подсказок
    private static final Map<String, Queue<String>> hintsInbox = new ConcurrentHashMap<>();

    public static void main(String[] args) {
        System.out.println("[Сервер Тайный Друг] Запущен на порту " + PORT);
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            while (true) {
                Socket socket = serverSocket.accept();
                new Thread(() -> handleClient(socket)).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void handleClient(Socket socket) {
        try (DataInputStream in = new DataInputStream(socket.getInputStream());
             DataOutputStream out = new DataOutputStream(socket.getOutputStream())) {

            int trafficType = in.readByte();
            String rawCommand;

            if (trafficType == 1) {
                int length = in.readInt();
                byte[] buffer = new byte[length];
                in.readFully(buffer);
                rawCommand = ProtoBufSimulator.deserialize(buffer);
                System.out.println("[Сервер] [Туннель] Получено: " + rawCommand);
            } else {
                rawCommand = in.readUTF();
                System.out.println("[Сервер] [Текст] Получено: " + rawCommand);
            }

            String[] parts = rawCommand.split("\\|");
            String action = parts[0];
            String response = "ERROR|Неизвестное действие";

            if (action.equals("REGISTER")) {
                String nick = parts[1];
                registeredUsers.add(nick);
                hintsInbox.putIfAbsent(nick, new ConcurrentLinkedQueue<>());
                response = "OK|Вы зарегистрированы как: " + nick;
            }
            else if (action.equals("ASSIGN")) {
                if (registeredUsers.size() < 2) {
                    response = "ERROR|Нужно минимум 2 участника для распределения!";
                } else {
                    List<String> list = new ArrayList<>(registeredUsers);
                    Collections.shuffle(list); // Перемешиваем случайным образом
                    pairs.clear();
                    for (int i = 0; i < list.size(); i++) {
                        String giver = list.get(i);
                        String receiver = list.get((i + 1) % list.size());
                        pairs.put(giver, receiver);
                    }
                    response = "OK|Жребий брошен! Тайные друзья успешно распределены.";
                }
            }
            else if (action.equals("HINT")) {
                String target = parts[1];
                String text = parts[2];
                if (registeredUsers.contains(target)) {
                    hintsInbox.get(target).add(text);
                    response = "OK|Подсказка анонимно отправлена для " + target;
                } else {
                    response = "ERROR|Пользователь " + target + " не найден.";
                }
            }
            else if (action.equals("INBOX")) {
                String myNick = parts[1];
                // Узнаем, кому данный игрок должен быть тайным другом
                String targetUser = "";
                for (Map.Entry<String, String> entry : pairs.entrySet()) {
                    if (entry.getKey().equals(myNick)) {
                        targetUser = entry.getValue();
                        break;
                    }
                }

                Queue<String> myHints = hintsInbox.get(myNick);
                StringBuilder sb = new StringBuilder("OK|");
                if (!targetUser.isEmpty()) {
                    sb.append("Вы являетесь тайным другом для: ").append(targetUser).append("\n");
                } else {
                    sb.append("Пары еще не распределены (нажмите Назначить пары)\n");
                }

                sb.append("Ваши анонимные подсказки:\n");
                if (myHints == null || myHints.isEmpty()) {
                    sb.append(" - (Подсказок пока нет)\n");
                } else {
                    for (String hint : myHints) {
                        sb.append(" 💡 ").append(hint).append("\n");
                    }
                }
                response = sb.toString();
            }
            else if (action.equals("GUESS")) {
                String myNick = parts[1];
                String guessName = parts[2];

                // Ищем, кто на самом деле является тайным другом для myNick
                String realFriend = "";
                for (Map.Entry<String, String> entry : pairs.entrySet()) {
                    if (entry.getValue().equals(myNick)) {
                        realFriend = entry.getKey();
                        break;
                    }
                }

                if (realFriend.isEmpty()) {
                    response = "ERROR|Игра еще не началась или пары не распределены.";
                } else if (realFriend.equalsIgnoreCase(guessName)) {
                    response = "OK|🎉 ПРАВИЛЬНО! " + guessName + " действительно ваш Тайный друг!";
                } else {
                    response = "OK|❌ НЕУГАДАЛ! " + guessName + " — не ваш тайный друг. Попробуйте еще раз.";
                }
            }

            out.writeByte(trafficType);
            if (trafficType == 1) {
                byte[] respBytes = ProtoBufSimulator.serialize(response);
                out.writeInt(respBytes.length);
                out.write(respBytes);
            } else {
                out.writeUTF(response);
            }
            out.flush();

        } catch (IOException e) {
            System.err.println("[Сервер] Соединение закрыто");
        }
    }
}