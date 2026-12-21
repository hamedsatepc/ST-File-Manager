# ST AI — model and license notice

ST AI uses the Qwen3-0.6B model in the LiteRT-LM INT4 artifact supplied by LiteRT Community.

- Model page: https://huggingface.co/litert-community/Qwen3-0.6B
- Model artifact: Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm
- Approximate download size: 328 MiB.
- Base model license: Apache-2.0.
- Android runtime: Google LiteRT-LM.
- The model is downloaded once to ST AI's private app storage.
- After download, prompts and responses are processed locally. ST AI does not send chat content to a remote endpoint.

Model runtime memory requirements are significantly larger than the model file size. The published Qwen3-0.6B measurements show roughly 1.9 GiB peak RSS on a Pixel 8a for one benchmark configuration. Actual RAM use and speed depend on device, Android version, runtime, context length, and system load. Low-memory devices may fail to load the model.

ST AI and ST File Manager are separate Android applications with independent application IDs, data directories, permissions, and APK builds.
