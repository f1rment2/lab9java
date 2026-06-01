import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import java.io.*;
import java.net.Socket;

public class ClientGUI extends Application {
    private TextField txtNick, txtTarget, txtMessage, txtGuess;
    private TextArea txtLog;
    private ComboBox<String> cmbSecurityLevel;

    private final String SERVER_IP = "127.0.0.1";
    private final int SERVER_PORT = 7000;
    private final int PROXY_PORT = 8000;

    @Override
    public void start(Stage primaryStage) {
        primaryStage.setTitle("Игра: Тайный Друг (Вариант 5)");

        // 1. Панель сети и защиты
        GridPane gridTop = new GridPane();
        gridTop.setPadding(new Insets(10));
        gridTop.setHgap(10); gridTop.setVgap(8);

        gridTop.add(new Label("Ваш Никнейм:"), 0, 0);
        txtNick = new TextField("Алиса");
        gridTop.add(txtNick, 1, 0);

        gridTop.add(new Label("Защита клиента:"), 0, 1);
        cmbSecurityLevel = new ComboBox<>();
        cmbSecurityLevel.getItems().addAll(
                "Уровень 0: Без защиты (Напрямую)",
                "У. 1: Прокси (Скрытие IP)",
                "У. 2: Туннель (ProtoBuf)",
                "У. 3: Прокси + Туннель (Полная анонимность)"
        );
        cmbSecurityLevel.getSelectionModel().select(0);
        gridTop.add(cmbSecurityLevel, 1, 1);

        Button btnRegister = new Button("1. Зарегистрироваться");
        Button btnAssign = new Button("⚠️ Назначить пары (Для всех)");
        Button btnInbox = new Button("2. Проверить статус и подсказки");

        gridTop.add(btnRegister, 0, 2);
        gridTop.add(btnAssign, 1, 2);
        gridTop.add(btnInbox, 0, 3);

        // 2. Действия в игре (Подсказки и Угадывание)
        GridPane gridCenter = new GridPane();
        gridCenter.setPadding(new Insets(10));
        gridCenter.setHgap(10); gridCenter.setVgap(8);

        gridCenter.add(new Label("Кому анонимную подсказку (Ник):"), 0, 0);
        txtTarget = new TextField("Боб");
        gridCenter.add(txtTarget, 1, 0);

        gridCenter.add(new Label("Текст подсказки:"), 0, 1);
        txtMessage = new TextField("Я люблю пиццу с ананасами");
        gridCenter.add(txtMessage, 1, 1);

        Button btnSendHint = new Button("Отправить подсказку");
        gridCenter.add(btnSendHint, 1, 2);

        gridCenter.add(new Label("Угадать своего друга (Введи Ник):"), 0, 4);
        txtGuess = new TextField("Боб");
        gridCenter.add(txtGuess, 1, 4);

        Button btnGuess = new Button("Проверить догадку 🤔");
        gridCenter.add(btnGuess, 1, 5);

        // Лог
        txtLog = new TextArea();
        txtLog.setEditable(false);
        txtLog.setPrefHeight(140);

        // Навешиваем логику на JavaFX кнопки
        btnRegister.setOnAction(e -> executeRequest("REGISTER|" + txtNick.getText().trim()));
        btnAssign.setOnAction(e -> executeRequest("ASSIGN"));
        btnInbox.setOnAction(e -> executeRequest("INBOX|" + txtNick.getText().trim()));
        btnSendHint.setOnAction(e -> executeRequest("HINT|" + txtTarget.getText().trim() + "|" + txtMessage.getText().trim()));
        btnGuess.setOnAction(e -> executeRequest("GUESS|" + txtNick.getText().trim() + "|" + txtGuess.getText().trim()));

        VBox mainLayout = new VBox(5);
        mainLayout.setPadding(new Insets(10));
        mainLayout.getChildren().addAll(gridTop, new Separator(), gridCenter, txtLog);

        Scene scene = new Scene(mainLayout, 520, 520);
        primaryStage.setScene(scene);
        primaryStage.show();
    }

    private void executeRequest(String command) {
        int level = cmbSecurityLevel.getSelectionModel().getSelectedIndex();
        int destinationPort = (level == 1 || level == 3) ? PROXY_PORT : SERVER_PORT;
        boolean isEncrypted = (level == 2 || level == 3);

        new Thread(() -> {
            try (Socket socket = new Socket("127.0.0.1", destinationPort);
                 DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                 DataInputStream in = new DataInputStream(socket.getInputStream())) {

                if (isEncrypted) {
                    byte[] data = ProtoBufSimulator.serialize(command);
                    out.writeByte(1);
                    out.writeInt(data.length);
                    out.write(data);
                } else {
                    out.writeByte(0);
                    out.writeUTF(command);
                }
                out.flush();

                int respType = in.readByte();
                String result;
                if (respType == 1) {
                    int len = in.readInt();
                    byte[] buf = new byte[len];
                    in.readFully(buf);
                    result = ProtoBufSimulator.deserialize(buf);
                } else {
                    result = in.readUTF();
                }

                writeLog(result);

            } catch (IOException ex) {
                writeLog("[Ошибка сети]: " + ex.getMessage());
            }
        }).start();
    }

    private void writeLog(String message) {
        Platform.runLater(() -> txtLog.appendText(message + "\n"));
    }

    public static void main(String[] args) {
        launch(args);
    }
}