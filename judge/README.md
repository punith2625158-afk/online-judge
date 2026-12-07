# Local judge worker

Experimental Java evaluator, independent of the web application. Linux with Docker and Python 3.11+ required. Use a disposable dedicated VM without secrets, sensitive mounts, or production access. Containers alone are not a security boundary adequate for hostile public workloads.

From the repository root:

    docker build -t online-judge-runner:local judge
    python3 judge/evaluate.py sum judge/samples/Main.java

Run deterministic evaluator unit tests:

    cd judge
    python3 -m unittest -v

The CLI launches a fresh constrained container for each test, compiles Main.java, runs it with test input, and stops on the first failure. Network disabled; no host volumes; non-root user; read-only root; bounded temporary storage, CPU, memory, PIDs, wall time and output. Results contain only verdict and counts, not hidden test input/output. Test cases are public fixtures because this repository is public.

Limitations: Docker and JVM isolation not independently audited; timeout and resource classification are approximate; daemon failure can prevent cleanup. No authentication, distributed queue, or API integration. Do not expose to public users. Future deployment needs hardened sandboxing (e.g. microVMs), worker recycling, admission control and security review. CI smoke test executes only repository-owned sample code.
