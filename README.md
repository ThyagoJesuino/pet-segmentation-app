***Pet Segmentation App***
Aplicativo Android para segmentação semântica de pets usando TensorFlow Lite.

**Sobre o App**
O app identifica e segmenta pets (cachorros/gatos) em imagens, destacando:

🔴 Vermelho = Pet

🟢 Verde = Borda do pet

**Ferramentas Utilizadas**
Ferramenta	Finalidade
TensorFlow Lite	Execução do modelo no Android
Google Colab	Treinamento do modelo
Android Studio	Desenvolvimento do app
Git/GitHub	Versionamento e entrega
**Treinamento (Colab)**
Framework: TensorFlow 2.20.0

Arquitetura: U-Net

Dataset: Oxford-IIIT Pet (30% - 1.104 imagens)

Tamanho da imagem: 128x128

Épocas: 10

Exportação: TensorFlow Lite (FP32)

Métricas Finais
IoU: 0.XX

Acurácia: 0.XX

**App (Android Studio)**
Linguagem: Java

SDK mínimo: API 24 (Android 7.0)

Execução: Local, offline

Precisão: FP32 (conforme solicitado)
