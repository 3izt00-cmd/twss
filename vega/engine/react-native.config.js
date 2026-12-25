module.exports = {
  dependency: {
    platforms: {
      kepler: {
        autolink: {
          TwssEngine: {
            libraryName: "libTwssEngine.so",
            linkDynamic: true,
            provider: "application",
            components: [],
            turbomodules: ["TwssEngine"]
          }
        }
      }
    }
  }
};
