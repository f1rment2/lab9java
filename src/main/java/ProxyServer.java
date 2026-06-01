import java.io.*;
import java.net.*;

public class ProxyServer {
    private static final int PROXY_PORT = 8000;
    private static final String SERVER_IP = "127.0.0.1";
    private static final int SERVER_PORT = 7000;

    public static void main(String[] args) {
        System.out.println("[Прокси-Сервер] Ожидает подключения на порту " + PROXY_PORT);
        try (ServerSocket serverSocket = new ServerSocket(PROXY_PORT)) {
            while (true) {
                Socket clientSocket = serverSocket.accept();
                new Thread(() -> routeTraffic(clientSocket)).start();
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void routeTraffic(Socket clientSocket) {
        try (
                DataInputStream clientIn = new DataInputStream(clientSocket.getInputStream());
                DataOutputStream clientOut = new DataOutputStream(clientSocket.getOutputStream());

                Socket serverSocket = new Socket(SERVER_IP, SERVER_PORT);
                DataInputStream serverIn = new DataInputStream(serverSocket.getInputStream());
                DataOutputStream serverOut = new DataOutputStream(serverSocket.getOutputStream())
        ) {
            // Пересылаем маркер типа трафика
            int trafficType = clientIn.readByte();
            serverOut.writeByte(trafficType);

            if (trafficType == 1) {
                int length = clientIn.readInt();
                byte[] buffer = new byte[length];
                clientIn.readFully(buffer);

                serverOut.writeInt(length);
                serverOut.write(buffer);
            } else {
                String text = clientIn.readUTF();
                serverOut.writeUTF(text);
            }
            serverOut.flush();

            // Перенаправляем ответ сервера обратно клиенту
            int serverTrafficType = serverIn.readByte();
            clientOut.writeByte(serverTrafficType);

            if (serverTrafficType == 1) {
                int length = serverIn.readInt();
                byte[] buffer = new byte[length];
                serverIn.readFully(buffer);

                clientOut.writeInt(length);
                clientOut.write(buffer);
            } else {
                String text = serverIn.readUTF();
                clientOut.writeUTF(text);
            }
            clientOut.flush();

        } catch (IOException e) {
            System.err.println("[Прокси] Ошибка проксирования: " + e.getMessage());
        }
    }
}