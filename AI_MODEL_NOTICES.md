# Offline AI model notice

ST AI uses the Qwen3-0.6B model in a LiteRT-LM-compatible INT4 artifact supplied by LiteRT Community.

- Model page: https://huggingface.co/litert-community/Qwen3-0.6B
- Base model: https://huggingface.co/Qwen/Qwen3-0.6B
- The model family supports more than 100 languages and dialects according to its model card.
- Model license: Apache-2.0.
- Runtime: Google LiteRT-LM for Android.
- The model file is downloaded once to app-private storage. Inference is performed locally; chat prompts are not sent to a remote AI endpoint.

The model is approximately 328 MiB. Peak memory use depends on the device, runtime, context length, and operating system; some phones may not have enough free RAM to load it.
