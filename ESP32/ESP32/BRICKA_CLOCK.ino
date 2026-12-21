
#include <Arduino.h>
#include <WiFi.h>
#include <WebServer.h>
#include <LittleFS.h>
#include <Arduino_GFX_Library.h>
#include <TJpg_Decoder.h>
#include <ArduinoJson.h>
#include <time.h>

#include "configuracoes.h"

// ==========================================
// PINOS ESP32-2432S028R
// ==========================================

#define TFT_MISO 12
#define TFT_MOSI 13
#define TFT_SCLK 14
#define TFT_CS   15
#define TFT_DC    2
#define TFT_RST  -1
#define TFT_BL   21

// ==========================================
// DISPLAY
// ==========================================

Arduino_DataBus *bus = new Arduino_ESP32SPI(
  TFT_DC,
  TFT_CS,
  TFT_SCLK,
  TFT_MOSI,
  TFT_MISO
);

Arduino_GFX *gfx = new Arduino_ILI9341(
  bus,
  TFT_RST,
  1,
  false
);

// ==========================================
// SERVIDOR
// ==========================================

WebServer server(HTTP_PORT);

// ==========================================
// CONFIGURAÇÕES DO RELÓGIO
// ==========================================

struct ClockConfig {

  bool format24 = true;
  bool showSeconds = true;
  bool showDate = true;

  uint8_t textSize = 4;

  uint16_t textColor = 0xFFFF;
  uint16_t dateColor = 0x07FF;

  String font = "classic";

};

ClockConfig cfg;

// ==========================================
// VARIÁVEIS
// ==========================================

unsigned long lastDraw = 0;

bool timeSynced = false;

String uploadError = "";

// ==========================================
// CONVERSÃO DE CORES
// ==========================================

uint16_t colorFromHex(String hex) {

  hex.replace("#", "");

  if (hex.length() != 6) {
    return 0xFFFF;
  }

  long number = strtol(
    hex.c_str(),
    nullptr,
    16
  );

  uint8_t r = (number >> 16) & 0xFF;
  uint8_t g = (number >> 8) & 0xFF;
  uint8_t b = number & 0xFF;

  return gfx->color565(r, g, b);
}

// ==========================================
// CARREGAR CONFIGURAÇÕES
// ==========================================

void loadConfig() {

  if (!LittleFS.exists(CONFIG_PATH)) {
    return;
  }

  File file = LittleFS.open(
    CONFIG_PATH,
    "r"
  );

  if (!file) return;

  JsonDocument doc;

  if (deserializeJson(doc, file) == DeserializationError::Ok) {

    cfg.format24 =
      doc["format24"] | true;

    cfg.showSeconds =
      doc["showSeconds"] | true;

    cfg.showDate =
      doc["showDate"] | true;

    cfg.textSize = constrain(
      (int)(doc["textSize"] | 4),
      1,
      6
    );

    cfg.textColor = colorFromHex(
      String((const char*)(
        doc["textColor"] | "#FFFFFF"
      ))
    );

    cfg.dateColor = colorFromHex(
      String((const char*)(
        doc["dateColor"] | "#00FFFF"
      ))
    );

    cfg.font =
      String((const char*)(
        doc["font"] | "classic"
      ));

  }

  file.close();
}

// ==========================================
// SALVAR CONFIGURAÇÕES
// ==========================================

void saveConfig() {

  JsonDocument doc;

  doc["format24"] = cfg.format24;
  doc["showSeconds"] = cfg.showSeconds;
  doc["showDate"] = cfg.showDate;

  doc["textSize"] = cfg.textSize;

  char textHex[8];
  char dateHex[8];

  snprintf(
    textHex,
    sizeof(textHex),
    "#%02X%02X%02X",
    ((cfg.textColor >> 11) & 31) * 255 / 31,
    ((cfg.textColor >> 5) & 63) * 255 / 63,
    (cfg.textColor & 31) * 255 / 31
  );

  snprintf(
    dateHex,
    sizeof(dateHex),
    "#%02X%02X%02X",
    ((cfg.dateColor >> 11) & 31) * 255 / 31,
    ((cfg.dateColor >> 5) & 63) * 255 / 63,
    (cfg.dateColor & 31) * 255 / 31
  );

  doc["textColor"] = textHex;
  doc["dateColor"] = dateHex;
  doc["font"] = cfg.font;

  File file = LittleFS.open(
    CONFIG_PATH,
    "w"
  );

  if (file) {

    serializeJson(doc, file);

    file.close();

  }

}

// ==========================================
// PAPEL DE PAREDE
// ==========================================

bool jpgOutput(
  int16_t x,
  int16_t y,
  uint16_t w,
  uint16_t h,
  uint16_t *bitmap
) {

  if (y >= SCREEN_HEIGHT) {
    return false;
  }

  gfx->draw16bitRGBBitmap(
    x,
    y,
    bitmap,
    w,
    h
  );

  return true;
}

void drawWallpaper() {

  if (LittleFS.exists(WALLPAPER_PATH)) {

    TJpgDec.setJpgScale(1);

    TJpgDec.setSwapBytes(true);

    TJpgDec.setCallback(jpgOutput);

    TJpgDec.drawFsJpg(
      0,
      0,
      WALLPAPER_PATH,
      LittleFS
    );

  } else {

    gfx->fillScreen(BLACK);

  }

}

// ==========================================
// DATA EM PORTUGUÊS
// ==========================================

String getDateString(struct tm *t) {

  const char* weekdays[] = {
    "DOMINGO",
    "SEGUNDA",
    "TERCA",
    "QUARTA",
    "QUINTA",
    "SEXTA",
    "SABADO"
  };

  char buffer[32];

  snprintf(
    buffer,
    sizeof(buffer),
    "%s, %02d/%02d/%04d",
    weekdays[t->tm_wday],
    t->tm_mday,
    t->tm_mon + 1,
    t->tm_year + 1900
  );

  return String(buffer);

}

// ==========================================
// DESENHAR RELÓGIO
// ==========================================

void drawClock() {

  struct tm t;

  if (!getLocalTime(&t, 20)) {

    gfx->fillScreen(BLACK);

    gfx->setTextColor(WHITE);

    gfx->setTextSize(2);

    gfx->setCursor(35, 110);

    gfx->print("AGUARDANDO NTP");

    return;

  }

  drawWallpaper();

  char timeBuffer[20];

  if (cfg.format24) {

    if (cfg.showSeconds) {

      strftime(
        timeBuffer,
        sizeof(timeBuffer),
        "%H:%M:%S",
        &t
      );

    } else {

      strftime(
        timeBuffer,
        sizeof(timeBuffer),
        "%H:%M",
        &t
      );

    }

  } else {

    if (cfg.showSeconds) {

      strftime(
        timeBuffer,
        sizeof(timeBuffer),
        "%I:%M:%S %p",
        &t
      );

    } else {

      strftime(
        timeBuffer,
        sizeof(timeBuffer),
        "%I:%M %p",
        &t
      );

    }

  }

  // HORÁRIO

  gfx->setTextSize(cfg.textSize);

  gfx->setTextColor(cfg.textColor);

  int16_t x1, y1;

  uint16_t width, height;

  gfx->getTextBounds(
    timeBuffer,
    0,
    0,
    &x1,
    &y1,
    &width,
    &height
  );

  int16_t x = (SCREEN_WIDTH - width) / 2;

  int16_t y = cfg.showDate ? 105 : 125;

  // Sombra

  gfx->setTextColor(BLACK);

  gfx->setCursor(x + 2, y + 2);

  gfx->print(timeBuffer);

  // Texto principal

  gfx->setTextColor(cfg.textColor);

  gfx->setCursor(x, y);

  gfx->print(timeBuffer);

  // DATA

  if (cfg.showDate) {

    String date = getDateString(&t);

    gfx->setTextSize(2);

    gfx->setTextColor(cfg.dateColor);

    gfx->getTextBounds(
      date.c_str(),
      0,
      0,
      &x1,
      &y1,
      &width,
      &height
    );

    gfx->setCursor(
      (SCREEN_WIDTH - width) / 2,
      165
    );

    gfx->print(date);

  }

}

// ==========================================
// API - STATUS
// ==========================================

void handleStatus() {

  JsonDocument doc;

  doc["ok"] = true;

  doc["ip"] = WiFi.localIP().toString();

  doc["ssid"] = WiFi.SSID();

  doc["format24"] = cfg.format24;

  doc["showSeconds"] = cfg.showSeconds;

  doc["showDate"] = cfg.showDate;

  doc["textSize"] = cfg.textSize;

  String output;

  serializeJson(doc, output);

  server.send(
    200,
    "application/json",
    output
  );

}

// ==========================================
// API - CONFIGURAÇÕES
// ==========================================

void handleConfig() {

  JsonDocument doc;

  DeserializationError error =
    deserializeJson(
      doc,
      server.arg("plain")
    );

  if (error) {

    server.send(
      400,
      "application/json",
      "{\"ok\":false}"
    );

    return;

  }

  cfg.format24 =
    doc["format24"] | cfg.format24;

  cfg.showSeconds =
    doc["showSeconds"] | cfg.showSeconds;

  cfg.showDate =
    doc["showDate"] | cfg.showDate;

  cfg.textSize = constrain(
    (int)(doc["textSize"] | cfg.textSize),
    1,
    6
  );

  cfg.textColor = colorFromHex(
    String((const char*)(
      doc["textColor"] | "#FFFFFF"
    ))
  );

  cfg.dateColor = colorFromHex(
    String((const char*)(
      doc["dateColor"] | "#00FFFF"
    ))
  );

  cfg.font =
    String((const char*)(
      doc["font"] | "classic"
    ));

  saveConfig();

  drawClock();

  server.send(
    200,
    "application/json",
    "{\"ok\":true}"
  );

}

// ==========================================
// API - PAPEL DE PAREDE
// ==========================================

void handleWallpaperUpload() {

  HTTPUpload& upload = server.upload();

  if (upload.status == UPLOAD_FILE_START) {

    uploadError = "";

    LittleFS.remove(WALLPAPER_PATH);

    File file = LittleFS.open(
      WALLPAPER_PATH,
      "w"
    );

    if (!file) {

      uploadError = "Falha ao criar arquivo";

    } else {

      file.close();

    }

  }

  else if (upload.status == UPLOAD_FILE_WRITE) {

    File file = LittleFS.open(
      WALLPAPER_PATH,
      "a"
    );

    if (file) {

      file.write(
        upload.buf,
        upload.currentSize
      );

      file.close();

    } else {

      uploadError = "Falha ao gravar arquivo";

    }

  }

  else if (upload.status == UPLOAD_FILE_END) {

    drawClock();

  }

}

void handleWallpaperResponse() {

  if (uploadError.length() > 0) {

    server.send(
      500,
      "application/json",
      "{\"ok\":false}"
    );

  } else {

    server.send(
      200,
      "application/json",
      "{\"ok\":true}"
    );

  }

}

// ==========================================
// INICIAR SERVIDOR
// ==========================================

void setupServer() {

  server.on(
    "/api/status",
    HTTP_GET,
    handleStatus
  );

  server.on(
    "/api/config",
    HTTP_POST,
    handleConfig
  );

  server.on(
    "/api/wallpaper",
    HTTP_POST,
    handleWallpaperResponse,
    handleWallpaperUpload
  );

  server.begin();

  Serial.println("Servidor HTTP iniciado");

}

// ==========================================
// CONECTAR WI-FI
// ==========================================

void connectWiFi() {

  if (strlen(WIFI_SSID) == 0) {

    Serial.println("Wi-Fi ainda nao configurado");

    return;

  }

  WiFi.mode(WIFI_STA);

  WiFi.begin(
    WIFI_SSID,
    WIFI_PASSWORD
  );

  Serial.print("Conectando ao Wi-Fi");

  unsigned long start = millis();

  while (
    WiFi.status() != WL_CONNECTED &&
    millis() - start < 20000
  ) {

    delay(300);

    Serial.print(".");

  }

  Serial.println();

  if (WiFi.status() == WL_CONNECTED) {

    Serial.println("Wi-Fi conectado!");

    Serial.print("IP: ");

    Serial.println(WiFi.localIP());

    // Sincronização NTP

    configTzTime(
      TZ_BRASILIA,
      "pool.ntp.org",
      "time.google.com",
      "br.pool.ntp.org"
    );

    setupServer();

  } else {

    Serial.println("Falha na conexao Wi-Fi");

  }

}

// ==========================================
// SETUP
// ==========================================

void setup() {

  Serial.begin(115200);

  pinMode(TFT_BL, OUTPUT);

  digitalWrite(TFT_BL, HIGH);

  gfx->begin();

  gfx->fillScreen(BLACK);

  if (!LittleFS.begin(true)) {

    Serial.println("Erro ao iniciar LittleFS");

  }

  loadConfig();

  connectWiFi();

  drawClock();

}

// ==========================================
// LOOP
// ==========================================

void loop() {

  if (WiFi.status() == WL_CONNECTED) {

    server.handleClient();

  }

  if (millis() - lastDraw >= 1000) {

    lastDraw = millis();

    drawClock();

  }

}
